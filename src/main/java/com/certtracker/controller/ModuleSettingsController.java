package com.certtracker.controller;

import com.certtracker.entity.ModuleSettings;
import com.certtracker.entity.UserAccount;
import com.certtracker.repository.ModuleSettingsRepository;
import com.certtracker.repository.UserAccountRepository;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.HashMap;

@RestController
@RequestMapping("/api/module-settings")
@CrossOrigin(origins = "*")
public class ModuleSettingsController {

    private final ModuleSettingsRepository settingsRepository;
    private final UserAccountRepository userRepository;

    private static final Set<String> ALLOWED_MODULES = Set.of(
            "WEBSITE",
            "NETWORK",
            "SERVER",
            "ENDPOINT",
            "APPLICATION",
            "API"
    );

    public ModuleSettingsController(
            ModuleSettingsRepository settingsRepository,
            UserAccountRepository userRepository) {

        this.settingsRepository = settingsRepository;
        this.userRepository = userRepository;
    }

    // GET ALL MODULE SETTINGS
    @GetMapping
    public ResponseEntity<?> getAllSettings(
            @RequestParam String email) {

        UserAccount user = findUser(email);

        if (user == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("message", "User not found."));
        }

        List<ModuleSettings> settings
                = settingsRepository.findAllByUser_Id(user.getId());

        List<Map<String, Object>> response = settings.stream()
                .map(this::toResponse)
                .toList();

        return ResponseEntity.ok(response);
    }

    // GET SINGLE MODULE SETTINGS
    @GetMapping("/{moduleName}")
    public ResponseEntity<?> getModuleSettings(
            @RequestParam String email,
            @PathVariable String moduleName) {

        if (!isValidModule(moduleName)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid module name."));
        }

        UserAccount user = findUser(email);

        if (user == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("message", "User not found."));
        }

        ModuleSettings settings = settingsRepository
                .findByUser_IdAndModuleName(
                        user.getId(),
                        moduleName.toUpperCase()
                )
                .orElse(null);

        if (settings == null) {
            return ResponseEntity.ok(
                    Map.of("message", "No settings saved for this module.")
            );
        }

        return ResponseEntity.ok(toResponse(settings));
    }

    // SAVE OR UPDATE MODULE SETTINGS
    @PutMapping("/{moduleName}")
    public ResponseEntity<?> updateModuleSettings(
            @RequestParam String email,
            @PathVariable String moduleName,
            @RequestBody ModuleSettingsRequest data) {

        if (!isValidModule(moduleName)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid module name."));
        }

        UserAccount user = findUser(email);

        if (user == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("message", "User not found."));
        }

        if (!isValid(data.checkInterval, 10, 3600)
                || !isValid(data.responseTimeLimit, 1, 600000)
                || !isValid(data.timeout, 100, 600000)
                || !isValid(data.failureThreshold, 1, 100)
                || !isValid(data.cpuThreshold, 1, 100)
                || !isValid(data.memoryThreshold, 1, 100)
                || !isValid(data.diskThreshold, 1, 100)) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Provided settings are outside the allowed limits."
                    ));
        }

        String module = moduleName.toUpperCase();

        ModuleSettings settings = settingsRepository
                .findByUser_IdAndModuleName(user.getId(), module)
                .orElseGet(ModuleSettings::new);

        settings.setUser(user);
        settings.setModuleName(module);
        settings.setCheckInterval(data.checkInterval);
        settings.setResponseTimeLimit(data.responseTimeLimit);
        settings.setTimeout(data.timeout);
        settings.setFailureThreshold(data.failureThreshold);
        settings.setCpuThreshold(data.cpuThreshold);
        settings.setMemoryThreshold(data.memoryThreshold);
        settings.setDiskThreshold(data.diskThreshold);

        ModuleSettings saved = settingsRepository.save(settings);

        return ResponseEntity.ok(Map.of(
                "message", "Module settings saved successfully.",
                "moduleName", saved.getModuleName(),
                "updatedAt", saved.getUpdatedAt()
        ));
    }

    // SAFE RESPONSE - USER PASSWORD IS NEVER RETURNED
    private Map<String, Object> toResponse(ModuleSettings settings) {

        Map<String, Object> response = new HashMap<>();

        response.put("id", settings.getId());
        response.put("moduleName", settings.getModuleName());
        response.put("checkInterval", settings.getCheckInterval());
        response.put("responseTimeLimit", settings.getResponseTimeLimit());
        response.put("timeout", settings.getTimeout());
        response.put("failureThreshold", settings.getFailureThreshold());
        response.put("cpuThreshold", settings.getCpuThreshold());
        response.put("memoryThreshold", settings.getMemoryThreshold());
        response.put("diskThreshold", settings.getDiskThreshold());
        response.put("updatedAt", settings.getUpdatedAt());

        return response;
    }

    private UserAccount findUser(String email) {

        if (email == null || email.isBlank()) {
            return null;
        }

        return userRepository
                .findByEmail(email.trim().toLowerCase())
                .orElse(null);
    }

    private boolean isValidModule(String moduleName) {
        return moduleName != null
                && ALLOWED_MODULES.contains(moduleName.toUpperCase());
    }

    private boolean isValid(Integer value, int min, int max) {
        return value == null || (value >= min && value <= max);
    }

    public static class ModuleSettingsRequest {

        public Integer checkInterval;
        public Integer responseTimeLimit;
        public Integer timeout;
        public Integer failureThreshold;

        public Integer cpuThreshold;
        public Integer memoryThreshold;
        public Integer diskThreshold;
    }
}
