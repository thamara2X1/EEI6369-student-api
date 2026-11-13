package lk.ac.ou.eei6369.studentapi.student;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, Long> {

    boolean existsByEmail(String email);

    boolean existsByRegistrationNo(String registrationNo);
}
