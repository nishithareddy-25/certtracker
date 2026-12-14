package com.certtracker;

import com.certtracker.entity.Certificate;
import com.certtracker.entity.EndpointDevice;
import com.certtracker.entity.MonitoredApi;
import com.certtracker.entity.NetworkDevice;
import com.certtracker.entity.ServerMetric;
import com.certtracker.entity.ServerNode;
import com.certtracker.entity.UserAccount;
import com.certtracker.entity.Website;
import com.certtracker.certtracker.repository.UniversalCertificateRepository;
import com.certtracker.repository.EndpointDeviceRepository;
import com.certtracker.repository.MonitoredApiRepository;
import com.certtracker.repository.NetworkDeviceRepository;
import com.certtracker.repository.ServerMetricRepository;
import com.certtracker.repository.ServerNodeRepository;
import com.certtracker.repository.UserAccountRepository;
import com.certtracker.repository.WebsiteRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@SpringBootApplication(exclude = {
        org.springframework.ai.model.ollama.autoconfigure.OllamaApiAutoConfiguration.class,
        org.springframework.ai.model.ollama.autoconfigure.OllamaChatAutoConfiguration.class,
        org.springframework.ai.model.ollama.autoconfigure.OllamaEmbeddingAutoConfiguration.class
})
@EnableScheduling
public class CerttrackerApplication {

    public static void main(String[] args) {
        SpringApplication.run(CerttrackerApplication.class, args);
    }

    @Bean
    CommandLineRunner initDefaultUser(UserAccountRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            String demoEmail = "admin@certtracker.local";
            System.out.println("COMMAND LINE RUNNER: Starting default user setup for " + demoEmail);
            if (!userRepository.existsByEmail(demoEmail)) {
                UserAccount admin = new UserAccount();
                admin.setName("Demo Admin");
                admin.setEmail(demoEmail);
                admin.setRole("ADMIN");
                String encoded = passwordEncoder.encode("admin123");
                admin.setPassword(encoded);
                userRepository.save(admin);
                userRepository.flush();
                System.out.println("COMMAND LINE RUNNER: Created default admin user: " + demoEmail + " / admin123");
                System.out.println("COMMAND LINE RUNNER: Encoded password hash: " + encoded.substring(0, 20) + "...");
            } else {
                UserAccount existing = userRepository.findByEmail(demoEmail).orElse(null);
                if (existing != null) {
                    String encoded = passwordEncoder.encode("admin123");
                    existing.setPassword(encoded);
                    existing.setRole("ADMIN");
                    userRepository.save(existing);
                    userRepository.flush();
                    System.out.println("COMMAND LINE RUNNER: Updated default admin user password: " + demoEmail + " / admin123");
                    System.out.println("COMMAND LINE RUNNER: Encoded password hash: " + encoded.substring(0, 20) + "...");
                }
            }
            // Verify
            UserAccount verify = userRepository.findByEmail(demoEmail).orElse(null);
            if (verify != null) {
                boolean match = passwordEncoder.matches("admin123", verify.getPassword());
                System.out.println("COMMAND LINE RUNNER: Verification - user found, password matches: " + match);
                System.out.println("COMMAND LINE RUNNER: Stored hash: " + verify.getPassword().substring(0, 20) + "...");
            } else {
                System.out.println("COMMAND LINE RUNNER: ERROR - user not found after save!");
            }
        };
    }

    @Bean
    @Transactional
    CommandLineRunner cleanupDuplicateRows(
            ServerNodeRepository serverNodeRepository,
            ServerMetricRepository serverMetricRepository,
            WebsiteRepository websiteRepository,
            EndpointDeviceRepository endpointDeviceRepository,
            NetworkDeviceRepository networkDeviceRepository,
            MonitoredApiRepository monitoredApiRepository,
            UniversalCertificateRepository certificateRepository) {
        return args -> {
            cleanupDuplicates(serverNodeRepository, "ipAddress", s -> s.getIpAddress());
            cleanupDuplicates(serverMetricRepository, "instanceId", s -> s.getInstanceId());
            cleanupDuplicates(websiteRepository, "url", w -> w.getUrl());
            cleanupDuplicates(endpointDeviceRepository, "hostname", e -> e.getHostname());
            cleanupDuplicates(networkDeviceRepository, "ipAddress", n -> n.getIpAddress());
            cleanupDuplicates(monitoredApiRepository, "apiUrl", a -> a.getApiUrl());
            cleanupDuplicates(certificateRepository, "fingerprint", c -> c.getFingerprint());
        };
    }

    private <T> void cleanupDuplicates(
            org.springframework.data.repository.CrudRepository<T, Long> repository,
            String fieldName,
            java.util.function.Function<T, String> keyExtractor) {

        List<T> all = (List<T>) repository.findAll();
        Map<String, List<T>> byKey = all.stream()
                .filter(e -> keyExtractor.apply(e) != null && !keyExtractor.apply(e).isBlank())
                .collect(Collectors.groupingBy(e -> keyExtractor.apply(e).trim().toLowerCase()));

        int removed = 0;
        for (List<T> dupes : byKey.values()) {
            if (dupes.size() > 1) {
                T keep = dupes.stream()
                        .min(Comparator.comparingLong(e -> getEntityId(e)))
                        .orElse(null);
                for (T dup : dupes) {
                    if (dup != keep && getEntityId(dup) != null) {
                        repository.deleteById(getEntityId(dup));
                        removed++;
                    }
                }
            }
        }
        if (removed > 0) {
            System.out.println("DUPLICATE CLEANUP: Removed " + removed + " duplicate " + fieldName + " rows.");
        }
    }

    private Long getEntityId(Object entity) {
        try {
            java.lang.reflect.Method method = entity.getClass().getMethod("getId");
            Object result = method.invoke(entity);
            return result != null ? Long.valueOf(result.toString()) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
