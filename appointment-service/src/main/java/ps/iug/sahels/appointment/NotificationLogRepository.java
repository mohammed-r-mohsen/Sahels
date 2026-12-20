package ps.iug.sahels.appointment;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {
    List<NotificationLog> findByClinicIdOrderBySentAtDesc(Long clinicId);
}
