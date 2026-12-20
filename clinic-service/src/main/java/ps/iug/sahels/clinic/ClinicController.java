package ps.iug.sahels.clinic;

import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/clinics")
public class ClinicController {
    record NewClinic(@NotBlank String name, @NotBlank String city) {}
    record NewDoctor(@NotBlank String name, @NotBlank String specialty, Integer consultationFee, Integer workStartHour, Integer workEndHour, String workingDays) {}
    record UpdateDoctor(String name, String specialty, Integer consultationFee, Integer workStartHour, Integer workEndHour, String workingDays) {}
    record NewStaff(@NotBlank String username, String password, String role, Long doctorId) {}
    record AuthReq(@NotBlank String username, @NotBlank String password, Long clinicId) {}
    record RegisterReq(@NotBlank String name, @NotBlank String city, @NotBlank String username, @NotBlank String password) {}
    record ChangePasswordReq(@NotBlank String currentPassword, @NotBlank @Size(min = 4) String newPassword) {}
    record ResetPasswordReq(@NotBlank @Size(min = 4) String newPassword) {}

    private final ClinicRepository clinics;
    private final DoctorRepository doctors;
    private final ClinicUserRepository users;

    public ClinicController(ClinicRepository clinics, DoctorRepository doctors, ClinicUserRepository users) {
        this.clinics = clinics;
        this.doctors = doctors;
        this.users = users;
    }

    @PostConstruct
    public void seedDefaultAccounts() {
        if (clinics.count() == 0) {
            Clinic c1 = new Clinic(); c1.name = "عيادة الابتسامة"; c1.city = "الرياض"; c1 = clinics.save(c1);
            Clinic c2 = new Clinic(); c2.name = "عيادة الرعاية"; c2.city = "جدة"; c2 = clinics.save(c2);
            Doctor d1 = new Doctor(); d1.clinicId = c1.id; d1.name = "د. علي شامية"; d1.specialty = "أسنان"; d1.consultationFee = 250; d1 = doctors.save(d1);
            Doctor d2 = new Doctor(); d2.clinicId = c2.id; d2.name = "د. سارة"; d2.specialty = "جلدية"; d2.consultationFee = 300; doctors.save(d2);
            saveUser(c1.id, "clinic1", "1234", "CLINIC_ADMIN", null);
            saveUser(c1.id, "doctor1", "1234", "DOCTOR", d1.id);
            saveUser(c1.id, "reception1", "1234", "RECEPTIONIST", null);
            saveUser(c2.id, "clinic2", "1234", "CLINIC_ADMIN", null);
        }
    }

    private ClinicUser saveUser(Long clinicId, String username, String rawPassword, String role, Long doctorId) {
        String cleanUser = username.trim();
        if (users.findByUsernameIgnoreCase(cleanUser).isPresent()) {
            return users.findByUsernameIgnoreCase(cleanUser).get();
        }
        ClinicUser u = new ClinicUser();
        u.clinicId = clinicId;
        u.username = cleanUser;
        u.role = (role != null && !role.isBlank()) ? role.trim().toUpperCase() : "CLINIC_ADMIN";
        u.doctorId = doctorId;
        u.passwordHash = hashPassword(rawPassword);
        return users.save(u);
    }

    @PostMapping("/auth/verify")
    public Map<String, Object> verifyLogin(@Valid @RequestBody AuthReq body) {
        ClinicUser u = users.findByUsernameIgnoreCase(body.username().trim())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "بيانات الدخول غير صحيحة"));
        if (!verifyPassword(body.password(), u.passwordHash)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "بيانات الدخول غير صحيحة");
        }
        return Map.of(
            "username", u.username,
            "clinicId", u.clinicId,
            "role", u.role,
            "doctorId", u.doctorId != null ? u.doctorId : 0L
        );
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> registerClinic(@Valid @RequestBody RegisterReq body) {
        String cleanUser = body.username().trim();
        if (users.findByUsernameIgnoreCase(cleanUser).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "اسم المستخدم مستخدم مسبقاً");
        }
        Clinic c = new Clinic();
        c.name = body.name().trim();
        c.city = body.city().trim();
        c = clinics.save(c);
        saveUser(c.id, cleanUser, body.password().trim(), "CLINIC_ADMIN", null);
        return Map.of("username", cleanUser, "clinicId", c.id, "clinic", c, "role", "CLINIC_ADMIN");
    }

    @PostMapping("/auth/change-password")
    @Transactional
    public Map<String, Object> changeOwnPassword(@RequestHeader("X-Username") String username,
                                                  @Valid @RequestBody ChangePasswordReq body) {
        ClinicUser u = users.findByUsernameIgnoreCase(username.trim())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "المستخدم غير موجود"));
        if (!verifyPassword(body.currentPassword(), u.passwordHash)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "كلمة المرور الحالية غير صحيحة");
        }
        u.passwordHash = hashPassword(body.newPassword().trim());
        users.save(u);
        return Map.of("status", "ok", "message", "تم تحديث كلمة المرور بنجاح");
    }

    @GetMapping
    public List<Clinic> all() { return clinics.findAll(); }

    @GetMapping("/{id}")
    public Clinic one(@PathVariable Long id) {
        return clinics.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Clinic create(@Valid @RequestBody NewClinic body) {
        Clinic c = new Clinic();
        c.name = body.name().trim();
        c.city = body.city().trim();
        return clinics.save(c);
    }

    @GetMapping("/{id}/doctors")
    public List<Doctor> doctors(@PathVariable Long id) {
        one(id);
        return doctors.findByClinicId(id);
    }

    @GetMapping("/{id}/doctors/{doctorId}")
    public Doctor doctor(@PathVariable Long id, @PathVariable Long doctorId) {
        return doctors.findByIdAndClinicId(doctorId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/{id}/doctors")
    @ResponseStatus(HttpStatus.CREATED)
    public Doctor addDoctor(@PathVariable Long id, @Valid @RequestBody NewDoctor body) {
        one(id);
        String cleanName = body.name().trim();
        if (doctors.existsByClinicIdAndNameIgnoreCase(id, cleanName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "الطبيب مسجل مسبقاً في هذه العيادة");
        }
        Doctor d = new Doctor();
        d.clinicId = id;
        d.name = cleanName;
        d.specialty = body.specialty().trim();
        d.consultationFee = (body.consultationFee() != null && body.consultationFee() > 0) ? body.consultationFee() : 200;
        d.workStartHour = (body.workStartHour() != null && body.workStartHour() >= 0 && body.workStartHour() <= 22) ? body.workStartHour() : 9;
        d.workEndHour = (body.workEndHour() != null && body.workEndHour() > d.workStartHour && body.workEndHour() <= 24) ? body.workEndHour() : 21;
        d.workingDays = (body.workingDays() != null && !body.workingDays().isBlank()) ? body.workingDays().trim() : "السبت - الخميس";
        return doctors.save(d);
    }

    @PatchMapping("/{id}/doctors/{doctorId}")
    @Transactional
    public Doctor updateDoctor(@PathVariable Long id, @PathVariable Long doctorId, @RequestBody UpdateDoctor body) {
        Doctor d = doctor(id, doctorId);
        if (body.name() != null && !body.name().isBlank()) {
            String cleanName = body.name().trim();
            if (!cleanName.equalsIgnoreCase(d.name) && doctors.existsByClinicIdAndNameIgnoreCase(id, cleanName)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "يوجد طبيب آخر بنفس الاسم في هذه العيادة");
            }
            d.name = cleanName;
        }
        if (body.specialty() != null && !body.specialty().isBlank()) d.specialty = body.specialty().trim();
        if (body.consultationFee() != null && body.consultationFee() > 0) d.consultationFee = body.consultationFee();
        if (body.workStartHour() != null && body.workStartHour() >= 0 && body.workStartHour() <= 22) d.workStartHour = body.workStartHour();
        if (body.workEndHour() != null && body.workEndHour() > d.workStartHour && body.workEndHour() <= 24) d.workEndHour = body.workEndHour();
        if (body.workingDays() != null && !body.workingDays().isBlank()) d.workingDays = body.workingDays().trim();
        return doctors.save(d);
    }

    @DeleteMapping("/{id}/doctors/{doctorId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteDoctor(@PathVariable Long id, @PathVariable Long doctorId) {
        Doctor d = doctor(id, doctorId);
        List<ClinicUser> linkedUsers = users.findByClinicIdAndDoctorId(id, doctorId);
        for (ClinicUser u : linkedUsers) {
            u.doctorId = null;
            users.save(u);
        }
        doctors.delete(d);
    }

    @GetMapping("/{id}/users")
    public List<Map<String, Object>> listUsers(@PathVariable Long id) {
        one(id);
        return users.findByClinicId(id).stream()
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", u.id);
                    m.put("clinicId", u.clinicId);
                    m.put("username", u.username);
                    m.put("role", u.role);
                    m.put("doctorId", u.doctorId != null ? u.doctorId : 0L);
                    return m;
                })
                .toList();
    }

    @PostMapping("/{id}/users")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> addUser(@PathVariable Long id, @Valid @RequestBody NewStaff body) {
        one(id);
        String cleanUser = body.username().trim();
        if (users.findByUsernameIgnoreCase(cleanUser).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "اسم المستخدم مستخدم مسبقاً");
        }
        String rawPass = (body.password() != null && !body.password().isBlank()) ? body.password().trim() : "1234";
        if (rawPass.length() < 4) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "كلمة المرور يجب أن تكون 4 أحرف على الأقل");
        }
        String role = (body.role() != null && !body.role().isBlank()) ? body.role().trim().toUpperCase() : "RECEPTIONIST";
        Long linkedDocId = body.doctorId();
        if ("DOCTOR".equals(role)) {
            if (linkedDocId == null || linkedDocId <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "يجب اختيار الطبيب المرتبط بهذا الحساب");
            }
            doctor(id, linkedDocId);
        } else {
            linkedDocId = null;
        }
        ClinicUser saved = saveUser(id, cleanUser, rawPass, role, linkedDocId);
        return Map.of(
            "id", saved.id,
            "clinicId", saved.clinicId,
            "username", saved.username,
            "role", saved.role,
            "doctorId", saved.doctorId != null ? saved.doctorId : 0L
        );
    }

    @PatchMapping("/{id}/users/{userId}/password")
    @Transactional
    public Map<String, Object> resetUserPassword(@PathVariable Long id, @PathVariable Long userId,
                                                 @Valid @RequestBody ResetPasswordReq body) {
        ClinicUser u = users.findByIdAndClinicId(userId, id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "المستخدم غير موجود في هذه العيادة"));
        u.passwordHash = hashPassword(body.newPassword().trim());
        users.save(u);
        return Map.of("status", "ok", "username", u.username, "message", "تم تغيير كلمة المرور للمستخدم بنجاح");
    }

    @DeleteMapping("/{id}/users/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteUser(@PathVariable Long id, @PathVariable Long userId,
                           @RequestHeader(value = "X-Username", defaultValue = "") String currentUsername) {
        ClinicUser u = users.findByIdAndClinicId(userId, id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "المستخدم غير موجود في هذه العيادة"));
        if (!currentUsername.isBlank() && u.username.equalsIgnoreCase(currentUsername.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "لا يمكنك حذف حسابك الحالي أثناء تسجيل الدخول");
        }
        users.delete(u);
    }

    private String hashPassword(String raw) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            PBEKeySpec spec = new PBEKeySpec(raw.toCharArray(), salt, 600_000, 256);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(salt) + "$" + Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private boolean verifyPassword(String raw, String stored) {
        try {
            String[] parts = stored.split("\\$");
            if (parts.length != 2) return false;
            byte[] salt = Base64.getDecoder().decode(parts[0]);
            byte[] expected = Base64.getDecoder().decode(parts[1]);
            PBEKeySpec spec = new PBEKeySpec(raw.toCharArray(), salt, 600_000, 256);
            byte[] actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) { return false; }
    }
}
