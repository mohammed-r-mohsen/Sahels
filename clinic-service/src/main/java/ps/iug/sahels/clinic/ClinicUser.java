package ps.iug.sahels.clinic;

import jakarta.persistence.*;

@Entity
@Table(name = "clinic_user")
public class ClinicUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public Long clinicId;
    @Column(unique = true, nullable = false)
    public String username;
    @Column(nullable = false)
    public String passwordHash;
    public String role = "CLINIC_ADMIN";
    public Long doctorId;
}
