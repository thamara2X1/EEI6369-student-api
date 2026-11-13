package lk.ac.ou.eei6369.studentapi.student;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class StudentService {

    private final StudentRepository repository;

    public StudentService(StudentRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<StudentResponse> findAll() {
        return repository.findAll().stream().map(StudentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public StudentResponse findById(Long id) {
        return StudentResponse.from(getOrThrow(id));
    }

    public StudentResponse create(StudentRequest request) {
        if (repository.existsByEmail(request.email())) {
            throw new DuplicateStudentException("Email already registered: " + request.email());
        }
        if (repository.existsByRegistrationNo(request.registrationNo())) {
            throw new DuplicateStudentException("Registration number already exists: " + request.registrationNo());
        }
        Student saved = repository.save(new Student(
                request.registrationNo(), request.fullName(), request.email(), request.programme()));
        return StudentResponse.from(saved);
    }

    public StudentResponse update(Long id, StudentRequest request) {
        Student student = getOrThrow(id);
        student.updateFrom(request);
        return StudentResponse.from(repository.save(student));
    }

    public void delete(Long id) {
        repository.delete(getOrThrow(id));
    }

    private Student getOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new StudentNotFoundException(id));
    }
}
