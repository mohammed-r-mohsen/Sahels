package ps.iug.sahels.appointment;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"doctorId", "startsAt"}))
public class Appointment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false) public Long clinicId;
    @Column(nullable = false) public Long doctorId;
    @Column(nullable = false) public String patientName;
    @Column(nullable = false) public String patientPhone;
    @Column(nullable = false) public LocalDateTime startsAt;
    @Column(nullable = false) public String status = "CONFIRMED";
    @Column(nullable = false) public String paymentStatus = "UNPAID";
    @Column(nullable = false) public String paymentMethod = "MADA";
    @Column(nullable = false) public String insuranceProvider = "نقدي / مدى";
    @Column(nullable = false) public Integer feeAmount = 200;
    @Column(nullable = false) public Integer vatAmount = 30;
    @Column(nullable = false) public Integer totalAmount = 230;
    @Column(columnDefinition = "TEXT") public String clinicalNotes = "";
    @Column(columnDefinition = "TEXT") public String prescription = "";
}
