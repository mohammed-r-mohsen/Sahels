package ps.iug.sahels.clinic;

import jakarta.persistence.*;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_clinic_doctor_name", columnNames = {"clinicId", "name"}))
public class Doctor {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false) public Long clinicId;
    @Column(nullable = false) public String name;
    @Column(nullable = false) public String specialty;
    @Column(nullable = false) public Integer consultationFee = 200;
    @Column(nullable = false) public Integer workStartHour = 9;
    @Column(nullable = false) public Integer workEndHour = 21;
    @Column(nullable = false) public String workingDays = "السبت - الخميس";
}
