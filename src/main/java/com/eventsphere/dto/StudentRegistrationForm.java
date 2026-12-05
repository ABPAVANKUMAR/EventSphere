package com.eventsphere.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StudentRegistrationForm {
    @NotBlank @Size(max=120)
    private String fullName;

    @NotBlank @Email @Size(max=190)
    private String email;

    @NotBlank @Size(min=8, max=72)
    private String password;

    @NotNull
    private Long institutionId;

    @NotNull
    private Long departmentId;

    @Size(max=120)
    private String course;

    @Pattern(regexp="^(?:|(?:\\+91)?[6-9][0-9]{9})$", message="Enter a valid Indian mobile number")
    private String phone;
}
