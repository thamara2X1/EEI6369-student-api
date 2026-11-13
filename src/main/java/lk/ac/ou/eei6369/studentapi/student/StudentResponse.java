package lk.ac.ou.eei6369.studentapi.student;

import java.time.Instant;

/** Outgoing representation (keeps the JPA entity out of the API contract). */
public record StudentResponse(
        Long id,
        String registrationNo,
        String fullName,
        String email,
        String programme,
        Instant createdAt) {

    static StudentResponse from(Student s) {
        return new StudentResponse(s.getId(), s.getRegistrationNo(), s.getFullName(),
                s.getEmail(), s.getProgramme(), s.getCreatedAt());
    }
}
