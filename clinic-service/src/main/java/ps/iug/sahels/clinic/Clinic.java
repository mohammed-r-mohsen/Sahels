package ps.iug.sahels.clinic;

import jakarta.persistence.*;

@Entity
public class Clinic {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    public String city;
}
