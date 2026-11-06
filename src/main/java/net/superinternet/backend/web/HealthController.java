package net.superinternet.backend.web;

import java.time.Instant;
import java.util.Map;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Log4j2
@RestController
@RequestMapping("/api")
public class HealthController {
    @GetMapping("/health")
    public Map<String, Object> health() {
        log.debug("Health check requested");
        return Map.of("status", "UP", "timestamp", Instant.now().toString());
    }
}
