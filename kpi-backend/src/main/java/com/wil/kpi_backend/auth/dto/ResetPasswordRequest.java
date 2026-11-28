package com.wil.kpi_backend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ResetPasswordRequest {

    @NotBlank
    @Size(max = 200)
    private String token;

    @NotBlank
    @Size(min = 12, max = 128)
    private String newPassword;
}
