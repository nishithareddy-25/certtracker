package com.certtracker.certtracker;

import com.certtracker.CerttrackerApplication;
import com.certtracker.certtracker.repository.UniversalCertificateRepository;
import com.certtracker.entity.Certificate;
import com.certtracker.entity.PasswordResetOtp;
import com.certtracker.entity.UserAccount;
import com.certtracker.repository.CertificateAlertRepository;
import com.certtracker.repository.PasswordResetOtpRepository;
import com.certtracker.repository.UserAccountRepository;
import com.certtracker.service.CertificateExpiryAlertService;
import com.certtracker.service.EmailNotificationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = CerttrackerApplication.class)
@AutoConfigureMockMvc
class CerttrackerApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private PasswordResetOtpRepository otpRepository;

    @Autowired
    private UniversalCertificateRepository certificateRepository;

    @Autowired
    private CertificateAlertRepository certificateAlertRepository;

    @Autowired
    private CertificateExpiryAlertService certificateExpiryAlertService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmailNotificationService emailService;

    @BeforeEach
    void cleanDatabase() {
        otpRepository.deleteAll();
        certificateAlertRepository.deleteAll();
        certificateRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void contextLoadsAndRootForwardsToIndex() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));

        mockMvc.perform(get("/login.html"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/js/auth-fetch.js"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/resources/health"))
                .andExpect(status().isOk());
    }

    @Test
    void unregisteredUsersAreRejectedWithoutCreatingAdminAccounts() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "ghost@example.com",
                                "password", "secret123"
                        ))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "ghost@example.com"
                        ))))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/auth/reset-local-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "ghost@example.com",
                                "newPassword", "hacked123"
                        ))))
                .andExpect(status().isBadRequest());

        assertThat(userRepository.findByEmail("ghost@example.com")).isEmpty();
        assertThat(userRepository.count()).isZero();
    }

    @Test
    void registrationBlocksAdminEscalationAndOtpPasswordResetWorksEndToEnd() throws Exception {
        // Attempt to self-register as ADMIN -> downgraded to USER
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Alice",
                                "email", "alice@example.com",
                                "role", "ADMIN",
                                "password", "initialPass1"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));

        // Request OTP
        MvcResult otpReqResult = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "alice@example.com"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresInMinutes").value(10))
                .andReturn();

        // Ensure OTP is NOT leaked in HTTP response
        String body = otpReqResult.getResponse().getContentAsString();
        assertThat(body).doesNotMatch(".*\\b\\d{6}\\b.*");

        ArgumentCaptor<String> emailBodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmail(anyString(), anyString(), emailBodyCaptor.capture());
        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(emailBodyCaptor.getValue());
        assertThat(matcher.find()).isTrue();
        String otp = matcher.group(1);

        // Wrong OTP fails
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "alice@example.com",
                                "otp", "000000".equals(otp) ? "111111" : "000000",
                                "newPassword", "newPass123"
                        ))))
                .andExpect(status().isBadRequest());

        // Valid OTP succeeds
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "alice@example.com",
                                "otp", otp,
                                "newPassword", "newPass123"
                        ))))
                .andExpect(status().isOk());

        // Replay of same OTP fails (single-use invalidation)
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "alice@example.com",
                                "otp", otp,
                                "newPassword", "anotherPass123"
                        ))))
                .andExpect(status().isBadRequest());

        // Old password fails, new password succeeds
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "alice@example.com",
                                "password", "initialPass1"
                        ))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "alice@example.com",
                                "password", "newPass123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void expiredOtpIsRejected() throws Exception {
        UserAccount user = new UserAccount();
        user.setName("Bob");
        user.setEmail("bob@example.com");
        user.setRole("USER");
        user.setPassword(passwordEncoder.encode("secret123"));
        userRepository.save(user);

        PasswordResetOtp expiredOtp = new PasswordResetOtp();
        expiredOtp.setEmail("bob@example.com");
        expiredOtp.setOtpHash(passwordEncoder.encode("654321"));
        expiredOtp.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        expiredOtp.setUsed(false);
        otpRepository.save(expiredOtp);

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "bob@example.com",
                                "otp", "654321",
                                "newPassword", "updated123"
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void springSecurityEnforcesAuthAndViewerRbac() throws Exception {
        // Unauthenticated protected endpoints return 401 JSON
        mockMvc.perform(get("/api/auth/profile").param("email", "anyone@example.com"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/websites")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "websiteName", "Test",
                                "url", "https://example.com"
                        ))))
                .andExpect(status().isUnauthorized());

        // Register a VIEWER and log in
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Viewer",
                                "email", "viewer@example.com",
                                "role", "VIEWER",
                                "password", "viewer123"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("VIEWER"));

        MvcResult viewerLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "viewer@example.com",
                                "password", "viewer123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String viewerToken = objectMapper.readTree(viewerLogin.getResponse().getContentAsString()).get("token").asText();

        // VIEWER can access own profile
        mockMvc.perform(get("/api/auth/profile")
                        .header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("viewer@example.com"));

        // VIEWER is forbidden from mutating resources (403)
        mockMvc.perform(post("/api/websites")
                        .header("Authorization", "Bearer " + viewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "websiteName", "Test",
                                "url", "https://example.com"
                        ))))
                .andExpect(status().isForbidden());

        // Register a standard USER and log in
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Operator",
                                "email", "operator@example.com",
                                "role", "USER",
                                "password", "operator123"
                        ))))
                .andExpect(status().isCreated());

        MvcResult opLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "operator@example.com",
                                "password", "operator123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String opToken = objectMapper.readTree(opLogin.getResponse().getContentAsString()).get("token").asText();

        // Operator can create and delete website
        MvcResult createdSite = mockMvc.perform(post("/api/websites")
                        .header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "websiteName", "Example Portal",
                                "url", "https://example.com"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.websiteName").value("Example Portal"))
                .andReturn();
        JsonNode siteJson = objectMapper.readTree(createdSite.getResponse().getContentAsString());
        long siteId = siteJson.get("id").asLong();

        mockMvc.perform(delete("/api/websites/" + siteId)
                        .header("Authorization", "Bearer " + opToken))
                .andExpect(status().isOk());

        // Reject expiryDate < issueDate
        MockMultipartFile certFile = new MockMultipartFile(
                "certificateFile", "test.pem", "application/x-pem-file", "dummy".getBytes());
        mockMvc.perform(multipart("/api/resources/verify/ssl")
                        .file(certFile)
                        .param("issueDate", "2026-12-31")
                        .param("expiryDate", "2026-01-01")
                        .header("Authorization", "Bearer " + opToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void certificateBadDatesDoNotCrashSerializationAndAlertsPersistEvenIfEmailFails() throws Exception {
        // Register and authenticate an operator to access certificate list
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Operator",
                                "email", "operator@example.com",
                                "role", "USER",
                                "password", "operator123"
                        ))))
                .andExpect(status().isCreated());

        MvcResult opLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "operator@example.com",
                                "password", "operator123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String opToken = objectMapper.readTree(opLogin.getResponse().getContentAsString()).get("token").asText();

        Certificate badDateCert = new Certificate();
        badDateCert.setCertificateName("malformed-date.crt");
        badDateCert.setExpiryDate("not-a-date");
        certificateRepository.save(badDateCert);

        Certificate expiringCert = new Certificate();
        expiringCert.setCertificateName("expiring.crt");
        expiringCert.setExpiryDate(LocalDate.now().plusDays(10).toString());
        expiringCert.setUserEmail("owner@example.com");
        certificateRepository.save(expiringCert);

        // Serialization does not throw 500 on malformed date (authenticated)
        mockMvc.perform(get("/api/resources/certificates")
                        .header("Authorization", "Bearer " + opToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].expiryStatus").value("UNKNOWN"));

        // Out-of-scan fixed UniversalCertificateController is now registered
        mockMvc.perform(get("/api/universal-resources/reports"))
                .andExpect(status().isOk());

        // Alert still persists even if email delivery fails
        doThrow(new RuntimeException("SMTP down"))
                .when(emailService).sendEmail(anyString(), anyString(), anyString());
        certificateExpiryAlertService.checkCertificateExpiry();

        assertThat(certificateAlertRepository.findAll()).isNotEmpty();
    }
}
