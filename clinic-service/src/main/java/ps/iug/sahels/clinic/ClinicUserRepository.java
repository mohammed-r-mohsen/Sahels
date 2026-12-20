package ps.iug.sahels.clinic;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicUserRepository extends JpaRepository<ClinicUser, Long> {
    Optional<ClinicUser> findByUsername(String username);
    Optional<ClinicUser> findByUsernameIgnoreCase(String username);
    Optional<ClinicUser> findByIdAndClinicId(Long id, Long clinicId);
    List<ClinicUser> findByClinicId(Long clinicId);
    List<ClinicUser> findByClinicIdAndDoctorId(Long clinicId, Long doctorId);
}
