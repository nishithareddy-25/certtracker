package com.certtracker;

import com.certtracker.entity.UserAccount;
import com.certtracker.repository.UserAccountRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.EnableScheduling;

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
}
