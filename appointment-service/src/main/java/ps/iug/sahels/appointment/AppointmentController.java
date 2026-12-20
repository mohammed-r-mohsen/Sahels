package ps.iug.sahels.appointment;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {
    record NewAppointment(@NotNull Long doctorId, @NotBlank String patientName,
                          @NotBlank String patientPhone, @NotNull @Future LocalDateTime startsAt,
                          String paymentMethod, String insuranceProvider) {}
    record PayRequest(String paymentMethod, String insuranceProvider) {}
    record EhrRequest(String clinicalNotes, String prescription, String status) {}
    record Details(Appointment appointment, ClinicClient.DoctorInfo doctor) {}

    private final AppointmentRepository repo;
    private final NotificationLogRepository notifs;
    private final ClinicClient clinic;

    @PersistenceContext
    private EntityManager em;

    public AppointmentController(AppointmentRepository repo, NotificationLogRepository notifs, ClinicClient clinic) {
        this.repo = repo;
        this.notifs = notifs;
        this.clinic = clinic;
    }

    private void setTenantContext(Long clinicId) {
        em.createNativeQuery("SELECT set_config('app.tenant_id', :tid, true)")
            .setParameter("tid", String.valueOf(clinicId))
            .getSingleResult();
    }

    private void logNotif(Long clinicId, Long apptId, String phone, String msg) {
        NotificationLog n = new NotificationLog();
        n.clinicId = clinicId;
        n.appointmentId = apptId;
        n.channel = "SMS / WhatsApp";
        n.recipientPhone = phone;
        n.message = msg;
        n.sentAt = LocalDateTime.now();
        notifs.save(n);
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Appointment> all(@RequestHeader("X-Clinic-Id") Long clinicId,
                                 @RequestHeader(value = "X-User-Role", defaultValue = "CLINIC_ADMIN") String role,
                                 @RequestHeader(value = "X-Doctor-Id", defaultValue = "0") Long doctorId) {
        setTenantContext(clinicId);
        if ("DOCTOR".equalsIgnoreCase(role)) {
            return (doctorId != null && doctorId > 0) ? repo.findByClinicIdAndDoctorId(clinicId, doctorId) : List.of();
        }
        return repo.findByClinicId(clinicId);
    }

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    public Map<String, Object> summary(@RequestHeader("X-Clinic-Id") Long clinicId) {
        setTenantContext(clinicId);
        List<Appointment> list = repo.findByClinicId(clinicId);
        long paidCount = list.stream().filter(a -> "PAID".equals(a.paymentStatus) || "INSURANCE_COVERED".equals(a.paymentStatus)).count();
        long completedCount = list.stream().filter(a -> "COMPLETED".equals(a.status)).count();
        int totalRevenue = list.stream()
                .filter(a -> "PAID".equals(a.paymentStatus) || "INSURANCE_COVERED".equals(a.paymentStatus))
                .mapToInt(a -> a.totalAmount != null ? a.totalAmount : 0).sum();
        int pendingRevenue = list.stream()
                .filter(a -> "UNPAID".equals(a.paymentStatus))
                .mapToInt(a -> a.totalAmount != null ? a.totalAmount : 0).sum();
        return Map.of(
                "totalAppointments", list.size(),
                "paidCount", paidCount,
                "completedCount", completedCount,
                "totalRevenueSar", totalRevenue,
                "pendingRevenueSar", pendingRevenue
        );
    }

    @GetMapping("/notifications")
    @Transactional(readOnly = true)
    public List<NotificationLog> notifications(@RequestHeader("X-Clinic-Id") Long clinicId) {
        setTenantContext(clinicId);
        return notifs.findByClinicIdOrderBySentAtDesc(clinicId);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Details one(@RequestHeader("X-Clinic-Id") Long clinicId,
                       @RequestHeader(value = "X-User-Role", defaultValue = "CLINIC_ADMIN") String role,
                       @RequestHeader(value = "X-Doctor-Id", defaultValue = "0") Long doctorId,
                       @PathVariable Long id) {
        setTenantContext(clinicId);
        Appointment a = repo.findByIdAndClinicId(id, clinicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if ("DOCTOR".equalsIgnoreCase(role) && (doctorId == null || doctorId <= 0 || !doctorId.equals(a.doctorId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "لا يمكنك الاطلاع على مواعيد طبيب آخر");
        }
        return new Details(a, clinic.doctor(clinicId, a.doctorId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Appointment create(@RequestHeader("X-Clinic-Id") Long clinicId,
                              @Valid @RequestBody NewAppointment body) {
        setTenantContext(clinicId);
        ClinicClient.DoctorInfo doc = clinic.doctor(clinicId, body.doctorId());
        int hour = body.startsAt().getHour();
        int startH = doc.workStartHour() != null ? doc.workStartHour() : 9;
        int endH = doc.workEndHour() != null ? doc.workEndHour() : 21;
        if (hour < startH || hour >= endH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Appointment outside doctor's shift hours (" + startH + ":00 - " + endH + ":00)");
        }
        int fee = doc.consultationFee() != null ? doc.consultationFee() : 200;
        int vat = (int) Math.round(fee * 0.15);
        String ins = (body.insuranceProvider() != null && !body.insuranceProvider().isBlank())
                ? body.insuranceProvider().trim() : "نقدي / مدى";
        String method = (body.paymentMethod() != null && !body.paymentMethod().isBlank())
                ? body.paymentMethod().trim() : "MADA";

        Appointment a = new Appointment();
        a.clinicId = clinicId;
        a.doctorId = body.doctorId();
        a.patientName = body.patientName();
        a.patientPhone = body.patientPhone();
        a.startsAt = body.startsAt();
        a.status = "CONFIRMED";
        a.paymentMethod = method;
        a.insuranceProvider = ins;
        a.paymentStatus = "NPHIES_INSURANCE".equalsIgnoreCase(method) ? "INSURANCE_COVERED" : "UNPAID";
        a.feeAmount = fee;
        a.vatAmount = vat;
        a.totalAmount = fee + vat;
        try {
            Appointment saved = repo.save(a);
            logNotif(clinicId, saved.id, saved.patientPhone,
                    "تأكيد حجز #" + saved.id + " مع " + doc.name() + " يوم " + saved.startsAt.toString().replace("T", " "));
            return saved;
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Time slot already booked");
        }
    }

    @PostMapping("/{id}/pay")
    @Transactional
    public Appointment pay(@RequestHeader("X-Clinic-Id") Long clinicId, @PathVariable Long id,
                           @RequestBody(required = false) PayRequest body) {
        setTenantContext(clinicId);
        Appointment a = repo.findByIdAndClinicId(id, clinicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (body != null && body.paymentMethod() != null && !body.paymentMethod().isBlank()) {
            a.paymentMethod = body.paymentMethod().trim();
        }
        if (body != null && body.insuranceProvider() != null && !body.insuranceProvider().isBlank()) {
            a.insuranceProvider = body.insuranceProvider().trim();
        }
        a.paymentStatus = "NPHIES_INSURANCE".equalsIgnoreCase(a.paymentMethod) ? "INSURANCE_COVERED" : "PAID";
        Appointment saved = repo.save(a);
        logNotif(clinicId, saved.id, saved.patientPhone,
                "إيصال سداد فاتورة #" + saved.id + " بمبلغ " + saved.totalAmount + " ر.س (" + saved.paymentMethod + ")");
        return saved;
    }

    @PatchMapping("/{id}/ehr")
    @Transactional
    public Appointment updateEhr(@RequestHeader("X-Clinic-Id") Long clinicId,
                                 @RequestHeader(value = "X-User-Role", defaultValue = "CLINIC_ADMIN") String role,
                                 @RequestHeader(value = "X-Doctor-Id", defaultValue = "0") Long doctorId,
                                 @PathVariable Long id,
                                 @RequestBody EhrRequest body) {
        setTenantContext(clinicId);
        Appointment a = repo.findByIdAndClinicId(id, clinicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if ("DOCTOR".equalsIgnoreCase(role) && (doctorId == null || doctorId <= 0 || !doctorId.equals(a.doctorId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "لا يمكنك تعديل السجل الطبي لموعد طبيب آخر");
        }
        if (body.clinicalNotes() != null) a.clinicalNotes = body.clinicalNotes().trim();
        if (body.prescription() != null) a.prescription = body.prescription().trim();
        if (body.status() != null && !body.status().isBlank()) a.status = body.status().trim();
        else a.status = "COMPLETED";
        Appointment saved = repo.save(a);
        logNotif(clinicId, saved.id, saved.patientPhone,
                "تم إصدار الوصفة الطبية والتشخيص للموعد #" + saved.id + " عبر السجل الإلكتروني (EHR)");
        return saved;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void cancel(@RequestHeader("X-Clinic-Id") Long clinicId, @PathVariable Long id) {
        setTenantContext(clinicId);
        Appointment a = repo.findByIdAndClinicId(id, clinicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        logNotif(clinicId, a.id, a.patientPhone, "إشعار إلغاء الموعد #" + a.id);
        repo.delete(a);
    }
}
