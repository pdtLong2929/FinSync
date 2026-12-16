package com.finsync.admin.controller;

import com.finsync.admin.dto.AdminDtos.AdminLoginResponse;
import com.finsync.admin.service.AdminAuthService;
import com.finsync.auth.dto.LoginRequest;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/auth")
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    public AdminAuthController(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @PostMapping("/admin-login")
    @Operation(operationId = "adminLogin", summary = "Authenticate administrator with ROLE_ADMIN and rate limiting")
    public ResponseEntity<AdminLoginResponse> adminLogin(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest servletRequest
    ) {
        String ip = servletRequest.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = servletRequest.getRemoteAddr();
        } else {
            ip = ip.split(",")[0].trim();
        }
        String userAgent = servletRequest.getHeader("User-Agent");
        return ResponseEntity.ok(adminAuthService.login(request, ip, userAgent));
    }
}
