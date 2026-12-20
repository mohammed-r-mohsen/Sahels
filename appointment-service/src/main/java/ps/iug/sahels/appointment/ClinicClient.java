package ps.iug.sahels.appointment;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ClinicClient {
    public record DoctorInfo(Long id, Long clinicId, String name, String specialty,
                             Integer consultationFee, Integer workStartHour,
                             Integer workEndHour, String workingDays) {}

    private final RestTemplate rest;

    public ClinicClient(RestTemplate rest) { this.rest = rest; }

    public DoctorInfo doctor(Long clinicId, Long doctorId) {
        try {
            return rest.getForObject("http://clinic-service/api/clinics/{c}/doctors/{d}",
                    DoctorInfo.class, clinicId, doctorId);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Doctor not found in this clinic");
        } catch (RestClientException | IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "clinic-service unavailable");
        }
    }
}
