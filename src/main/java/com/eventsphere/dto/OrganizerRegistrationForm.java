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
public class OrganizerRegistrationForm {
    @NotBlank
    @Size(max = 120)
    private String fullName;

    @NotBlank
    @Email
    @Size(max = 190)
    private String email;

    @NotBlank
    @Size(min = 8, max = 72)
    private String password;

    @NotNull(message = "Select an institution.")
    private Long institutionId;

    @NotNull(message = "Select a department.")
    private Long departmentId;

    @NotBlank
    @Pattern(regexp="^(?:\\+91)?[6-9][0-9]{9}$", message="Enter a valid Indian mobile number")
    @Size(max = 30)
    private String phone;

    @NotBlank(message = "Explain why you want to organize events.")
    @Size(max = 2000)
    private String applicationReason;
}
