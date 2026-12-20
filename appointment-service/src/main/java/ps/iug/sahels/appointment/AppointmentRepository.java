package ps.iug.sahels.appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByClinicId(Long clinicId);
    List<Appointment> findByClinicIdAndDoctorId(Long clinicId, Long doctorId);
    Optional<Appointment> findByIdAndClinicId(Long id, Long clinicId);
}
