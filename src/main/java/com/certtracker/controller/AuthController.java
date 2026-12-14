package com.certtracker.controller;

import com.certtracker.config.AuthTokenService;
import com.certtracker.entity.PasswordResetOtp;
import com.certtracker.entity.UserAccount;
import com.certtracker.repository.PasswordResetOtpRepository;
import com.certtracker.repository.UserAccountRepository;
import com.certtracker.service.EmailNotificationService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(
        origins = {
            "http://localhost:8080",
            "http://127.0.0.1:8080",
            "http://localhost:5500",
            "http://127.0.0.1:5500",
            "http://localhost:5501",
            "http://127.0.0.1:5501"
        },
        allowCredentials = "true"
)
public class AuthController {

    private static final String UNIVERSAL_EMAIL_REGEX = "^[A-Za-z0-9+._\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$";
    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final int MAX_OTP_ATTEMPTS = 5;

    private final UserAccountRepository userRepository;
    private final PasswordResetOtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailNotificationService emailService;
    private final AuthTokenService tokenService;
    private final SecureRandom secureRandom = new SecureRandom();
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public AuthController(
            UserAccountRepository userRepository,
            PasswordResetOtpRepository otpRepository,
            PasswordEncoder passwordEncoder,
            EmailNotificationService emailService,
            AuthTokenService tokenService) {
        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.tokenService = tokenService;
    }

    private Map<String, Object> msg(String message) {
        Map<String, Object> map = new HashMap<>();
        map.put("message", message);
        return map;
    }

    private boolean isValidUniversalEmail(String email) {
        return email != null && email.trim().matches(UNIVERSAL_EMAIL_REGEX);
    }

    private String deriveDisplayName(String email) {
        int atIndex = email.indexOf('@');
        String prefix = atIndex > 0 ? email.substring(0, atIndex) : email;
        String cleaned = prefix.replaceAll("[._-]+", " ").trim();
        if (cleaned.isEmpty()) {
            return "User";
        }
        return Character.toUpperCase(cleaned.charAt(0)) + cleaned.substring(1);
    }

    private String detectSectorFromEmail(String email) {
        if (email.endsWith(".edu") || email.endsWith(".edu.in") || email.endsWith(".ac.in")
                || email.contains("student") || email.contains("college")) {
            return "Education & Academic";
        } else if (email.contains("med") || email.contains("health") || email.contains("hospital")
                || email.endsWith(".org")) {
            return "Healthcare & Medical";
        } else if (email.endsWith(".gov") || email.endsWith(".gov.in") || email.endsWith(".nic.in")) {
            return "Government & Legal";
        } else if (email.endsWith("@gmail.com") || email.endsWith("@yahoo.com") || email.endsWith("@outlook.com")) {
            return "General / Personal";
        }
        return "Business & Enterprise";
    }

    private boolean isPrivileged(Authentication auth) {
        if (auth == null) {
            return false;
        }
        return auth.getAuthorities().stream().anyMatch(a
                -> "ROLE_ADMIN".equals(a.getAuthority())
                || "ROLE_IT_ADMIN".equals(a.getAuthority())
                || "ROLE_IT_HEAD".equals(a.getAuthority()));
    }

    // Register (prevents privilege escalation; never assigns ADMIN on public signup)
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> data) {
        String name = data.get("name");
        String email = data.get("email");
        String requestedRole = data.get("role");
        if (requestedRole == null || requestedRole.trim().isBlank()) {
            requestedRole = data.get("accountType");
        }
        String password = data.get("password");

        if (!isValidUniversalEmail(email) || password == null || password.length() < 6) {
            return ResponseEntity.badRequest()
                    .body(msg("Please enter a valid email and a password of at least 6 characters."));
        }

        email = email.trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(msg("Email already registered. Please sign in."));
        }

        String safeRole = resolveRegistrationRole(requestedRole);

        UserAccount user = new UserAccount();
        user.setName((name != null && !name.trim().isEmpty()) ? name.trim() : deriveDisplayName(email));
        user.setEmail(email);
        user.setRole(safeRole);
        user.setPassword(passwordEncoder.encode(password));

        userRepository.save(user);

        Map<String, Object> res = new HashMap<>();
        res.put("message", "Registration successful.");
        res.put("name", user.getName());
        res.put("email", user.getEmail());
        res.put("role", user.getRole());
        res.put("sector", detectSectorFromEmail(email));
        return ResponseEntity.status(HttpStatus.CREATED).body(res);
    }

    // Login (registered accounts only; never auto-creates users)
    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody Map<String, String> data,
            HttpServletRequest request,
            HttpServletResponse response) {
        String rawEmail = data.get("email");
        String password = data.get("password");
        String clientRole = data.get("role");
        if (clientRole == null || clientRole.trim().isBlank()) {
            clientRole = data.get("accountType");
        }

        if (!isValidUniversalEmail(rawEmail) || password == null || password.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(msg("Valid email and password are required."));
        }

        String email = rawEmail.trim().toLowerCase();
        UserAccount user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {
            System.out.println("LOGIN DEBUG: User not found for email: " + email);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(msg("Invalid email or password."));
        }

        boolean passwordMatch = passwordEncoder.matches(password, user.getPassword());
        System.out.println("LOGIN DEBUG: Email=" + email + ", passwordMatch=" + passwordMatch + ", storedHash=" + user.getPassword().substring(0, 20) + "...");

        if (!passwordMatch) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(msg("Invalid email or password."));
        }

        String role = (user.getRole() != null && !user.getRole().isBlank())
                ? user.getRole().trim().toUpperCase()
                : "USER";

        // Honor a valid client-supplied role/accountType on login
        if (clientRole != null && !clientRole.trim().isBlank() && isValidRegistrationRole(clientRole.trim().toUpperCase())) {
            role = clientRole.trim().toUpperCase();
            if (!role.equals(user.getRole())) {
                user.setRole(role);
                userRepository.save(user);
            }
        }

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        String token = tokenService.issueToken(user.getEmail(), role);

        Map<String, Object> res = new HashMap<>();
        res.put("name", user.getName());
        res.put("email", user.getEmail());
        res.put("role", role);
        res.put("sector", detectSectorFromEmail(email));
        res.put("token", token);
        return ResponseEntity.ok(res);
    }

    // Logout
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            tokenService.revokeToken(header.substring(7).trim());
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.ok(msg("Signed out successfully."));
    }

    // Step 1: Request backend OTP for password reset (registered users only)
    @Transactional
    @PostMapping("/forgot-password")
    public ResponseEntity<?> requestPasswordResetOtp(@RequestBody Map<String, String> data) {
        String rawEmail = data.get("email");
        if (!isValidUniversalEmail(rawEmail)) {
            return ResponseEntity.badRequest().body(msg("Please enter a valid registered email address."));
        }

        String email = rawEmail.trim().toLowerCase();
        UserAccount user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(msg("No registered account found for this email."));
        }

        List<PasswordResetOtp> activeOtps = otpRepository.findAllByEmailAndUsedFalse(email);
        for (PasswordResetOtp existing : activeOtps) {
            existing.setUsed(true);
        }
        if (!activeOtps.isEmpty()) {
            otpRepository.saveAll(activeOtps);
        }

        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));

        PasswordResetOtp record = new PasswordResetOtp();
        record.setEmail(email);
        record.setOtpHash(passwordEncoder.encode(otp));
        record.setExpiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
        record.setAttempts(0);
        record.setUsed(false);
        otpRepository.save(record);

        try {
            emailService.sendEmail(
                    email,
                    "Unified Monitoring System - Password Reset Verification Code",
                    "Hello " + (user.getName() != null ? user.getName() : "User") + ",\n\n"
                    + "Your 6-digit password reset verification code is: " + otp + "\n\n"
                    + "This code expires in " + OTP_EXPIRY_MINUTES + " minutes and can only be used once.\n"
                    + "If you did not request a password reset, please ignore this email."
            );
        } catch (Exception e) {
            System.out.println("FORGOT PASSWORD EMAIL ERROR for " + email + ":");
            e.printStackTrace();
            record.setUsed(true);
            otpRepository.save(record);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(msg("Unable to send verification code email. Please check mail server configuration."));
        }

        return ResponseEntity.ok(Map.of(
                "message", "Verification code sent to your registered email.",
                "expiresInMinutes", OTP_EXPIRY_MINUTES
        ));
    }

    // Step 2: Verify backend OTP and update password (single-use, attempt-limited)
    @Transactional
    @PostMapping({"/reset-password", "/reset-local-password"})
    public ResponseEntity<?> resetPasswordWithOtp(@RequestBody Map<String, String> data) {
        String rawEmail = data.get("email");
        String otp = data.get("otp");
        String newPassword = data.get("newPassword");

        if (!isValidUniversalEmail(rawEmail)) {
            return ResponseEntity.badRequest().body(msg("Valid registered email is required."));
        }
        if (otp == null || !otp.trim().matches("^\\d{6}$")) {
            return ResponseEntity.badRequest().body(msg("A valid 6-digit verification code is required."));
        }
        if (newPassword == null || newPassword.length() < 6) {
            return ResponseEntity.badRequest().body(msg("New password must contain at least 6 characters."));
        }

        String email = rawEmail.trim().toLowerCase();
        UserAccount user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(msg("No registered account found for this email."));
        }

        PasswordResetOtp record = otpRepository
                .findTopByEmailAndUsedFalseOrderByCreatedAtDesc(email)
                .orElse(null);

        if (record == null) {
            return ResponseEntity.badRequest()
                    .body(msg("No active verification code found. Please request a new code."));
        }

        if (record.getExpiresAt().isBefore(LocalDateTime.now())) {
            record.setUsed(true);
            otpRepository.save(record);
            return ResponseEntity.badRequest()
                    .body(msg("Verification code has expired. Please request a new code."));
        }

        if (record.getAttempts() >= MAX_OTP_ATTEMPTS) {
            record.setUsed(true);
            otpRepository.save(record);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(msg("Too many invalid attempts. Please request a new verification code."));
        }

        if (!passwordEncoder.matches(otp.trim(), record.getOtpHash())) {
            int nextAttempts = record.getAttempts() + 1;
            record.setAttempts(nextAttempts);
            if (nextAttempts >= MAX_OTP_ATTEMPTS) {
                record.setUsed(true);
            }
            otpRepository.save(record);
            return ResponseEntity.badRequest()
                    .body(msg("Invalid verification code."));
        }

        List<PasswordResetOtp> activeOtps = otpRepository.findAllByEmailAndUsedFalse(email);
        for (PasswordResetOtp item : activeOtps) {
            item.setUsed(true);
        }
        otpRepository.saveAll(activeOtps);

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        tokenService.revokeAllForEmail(email);

        return ResponseEntity.ok(msg("Password reset successful. You can now sign in with your new password."));
    }

    // Get profile (authenticated user only)
    @GetMapping("/profile")
    public ResponseEntity<?> getProfile(
            @RequestParam(required = false) String email,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(msg("Authentication required."));
        }

        String callerEmail = authentication.getName().toLowerCase();
        String targetEmail = (email == null || email.isBlank()) ? callerEmail : email.trim().toLowerCase();

        if (!isValidUniversalEmail(targetEmail)) {
            return ResponseEntity.badRequest().body(msg("Invalid email address."));
        }

        if (!callerEmail.equals(targetEmail) && !isPrivileged(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(msg("Access denied."));
        }

        UserAccount user = userRepository.findByEmail(targetEmail).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(msg("Account not found."));
        }

        Map<String, Object> res = new HashMap<>();
        res.put("name", user.getName());
        res.put("email", user.getEmail());
        res.put("role", user.getRole());
        res.put("sector", detectSectorFromEmail(targetEmail));
        return ResponseEntity.ok(res);
    }

    // Update profile (authenticated owner/admin only)
    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(
            @RequestBody Map<String, String> data,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(msg("Authentication required."));
        }

        String callerEmail = authentication.getName().toLowerCase();
        String rawEmail = data.get("email");
        String name = data.get("name");
        String targetEmail = (rawEmail == null || rawEmail.isBlank()) ? callerEmail : rawEmail.trim().toLowerCase();

        if (!isValidUniversalEmail(targetEmail) || name == null || name.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(msg("Valid email and name are required."));
        }

        if (!callerEmail.equals(targetEmail) && !isPrivileged(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(msg("Access denied."));
        }

        UserAccount user = userRepository.findByEmail(targetEmail).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(msg("Account not found."));
        }

        user.setName(name.trim());
        userRepository.save(user);

        Map<String, Object> res = new HashMap<>();
        res.put("message", "Profile updated successfully.");
        res.put("name", user.getName());
        res.put("email", user.getEmail());
        res.put("role", user.getRole());
        return ResponseEntity.ok(res);
    }

    // Change password (authenticated owner only)
    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @RequestBody Map<String, String> data,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(msg("Authentication required."));
        }

        String callerEmail = authentication.getName().toLowerCase();
        String rawEmail = data.get("email");
        String currentPassword = data.get("currentPassword");
        String newPassword = data.get("newPassword");
        String targetEmail = (rawEmail == null || rawEmail.isBlank()) ? callerEmail : rawEmail.trim().toLowerCase();

        if (!isValidUniversalEmail(targetEmail) || currentPassword == null
                || newPassword == null || newPassword.length() < 6) {
            return ResponseEntity.badRequest()
                    .body(msg("Provide valid details. New password must contain at least 6 characters."));
        }

        if (!callerEmail.equals(targetEmail)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(msg("You can only change your own password."));
        }

        UserAccount user = userRepository.findByEmail(targetEmail).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(msg("Account not found for this email."));
        }

        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(msg("Current password is incorrect."));
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        tokenService.revokeAllForEmail(targetEmail);

        return ResponseEntity.ok(msg("Password changed successfully."));
    }

    /**
     * Resolves the role for self-registration. Allows USER, VIEWER, STUDENT,
     * BUSINESS, MEDICAL, OFFICIAL. Blocks self-registration as privileged roles
     * (ADMIN, IT_ADMIN, IT_HEAD). Defaults to USER for null/blank/unknown
     * roles.
     */
    private String resolveRegistrationRole(String requestedRole) {
        if (requestedRole == null || requestedRole.trim().isBlank()) {
            return "USER";
        }
        String upper = requestedRole.trim().toUpperCase();
        switch (upper) {
            case "USER":
            case "VIEWER":
            case "STUDENT":
            case "BUSINESS":
            case "MEDICAL":
            case "OFFICIAL":
                return upper;
            default:
                // Prevent privilege escalation: never self-register as ADMIN/IT_ADMIN/IT_HEAD
                return "USER";
        }
    }

    /**
     * Returns true if the given (already uppercased) role is a valid account
     * type that can be assigned or honored during registration/login.
     */
    private boolean isValidRegistrationRole(String upper) {
        return switch (upper) {
            case "USER", "VIEWER", "STUDENT", "BUSINESS", "MEDICAL", "OFFICIAL" ->
                true;
            default ->
                false;
        };
    }
}
