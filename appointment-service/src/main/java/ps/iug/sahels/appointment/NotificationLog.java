package ps.iug.sahels.appointment;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notification_log")
public class NotificationLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false) public Long clinicId;
    public Long appointmentId;
    @Column(nullable = false) public String channel = "SMS/WhatsApp";
    @Column(nullable = false) public String recipientPhone;
    @Column(nullable = false, columnDefinition = "TEXT") public String message;
    @Column(nullable = false) public LocalDateTime sentAt = LocalDateTime.now();
}
