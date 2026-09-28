package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;

/** Body for POST /api/auth/reset-password. */
public class ResetPasswordRequest {
    @NotBlank(message = "Token is required")
    private String token;

    @NotBlank(message = "Password is required")
    @StrongPassword   // the same rule as registration (PasswordRules)
    private String newPassword;

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
}
