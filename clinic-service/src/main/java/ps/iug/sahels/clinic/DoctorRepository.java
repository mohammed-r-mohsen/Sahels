package ps.iug.sahels.clinic;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    List<Doctor> findByClinicId(Long clinicId);
    Optional<Doctor> findByIdAndClinicId(Long id, Long clinicId);
    boolean existsByClinicIdAndNameIgnoreCase(Long clinicId, String name);
}
