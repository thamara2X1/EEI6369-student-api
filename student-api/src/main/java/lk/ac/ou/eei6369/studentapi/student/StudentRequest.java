package lk.ac.ou.eei6369.studentapi.student;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Incoming payload for create / update. */
public record StudentRequest(
        @NotBlank @Size(max = 20) String registrationNo,
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(max = 100) String programme) {
}
