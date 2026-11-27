package com.wil.kpi_backend.user.dto;

import com.wil.kpi_backend.common.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UserCreateRequest {

    @NotBlank
    @Size(max = 80)
    @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Use letters, numbers, dots, hyphens, or underscores only.")
    private String username;

    @NotBlank
    @Size(max = 120)
    private String name;

    @NotBlank
    @Email
    @Size(max = 255)
    private String email;

    @NotNull
    private Role role;

    @NotBlank
    @Size(min = 12, max = 128)
    private String password;
}
