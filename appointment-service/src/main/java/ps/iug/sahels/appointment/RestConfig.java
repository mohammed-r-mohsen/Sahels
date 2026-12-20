package ps.iug.sahels.appointment;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.*;
import org.springframework.web.client.RestTemplate;

@Configuration
public class RestConfig {
    @Bean @LoadBalanced
    RestTemplate restTemplate() { return new RestTemplate(); }
}
