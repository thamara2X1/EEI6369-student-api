package lk.ac.ou.eei6369.studentapi.student;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentRepository repository;

    @InjectMocks
    private StudentService service;

    private static StudentRequest request() {
        return new StudentRequest("S12345", "Nimal Perera", "nimal@ou.ac.lk", "BSc Software Engineering");
    }

    private static Student student(long id) {
        Student s = new Student("S12345", "Nimal Perera", "nimal@ou.ac.lk", "BSc Software Engineering");
        s.setId(id);
        return s;
    }

    @Test
    void findAllReturnsMappedStudents() {
        when(repository.findAll()).thenReturn(List.of(student(1L), student(2L)));

        List<StudentResponse> result = service.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).fullName()).isEqualTo("Nimal Perera");
    }

    @Test
    void findByIdReturnsStudent() {
        when(repository.findById(1L)).thenReturn(Optional.of(student(1L)));

        assertThat(service.findById(1L).id()).isEqualTo(1L);
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99L))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void createSavesNewStudent() {
        when(repository.existsByEmail("nimal@ou.ac.lk")).thenReturn(false);
        when(repository.existsByRegistrationNo("S12345")).thenReturn(false);
        when(repository.save(any(Student.class))).thenReturn(student(1L));

        StudentResponse created = service.create(request());

        assertThat(created.id()).isEqualTo(1L);
        assertThat(created.email()).isEqualTo("nimal@ou.ac.lk");
    }

    @Test
    void createRejectsDuplicateEmail() {
        when(repository.existsByEmail("nimal@ou.ac.lk")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(DuplicateStudentException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void createRejectsDuplicateRegistrationNo() {
        when(repository.existsByEmail("nimal@ou.ac.lk")).thenReturn(false);
        when(repository.existsByRegistrationNo("S12345")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(DuplicateStudentException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void updateChangesFields() {
        Student existing = student(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);

        StudentRequest changed = new StudentRequest("S12345", "Nimal K. Perera", "nimal.k@ou.ac.lk", "BSc SE");
        StudentResponse updated = service.update(1L, changed);

        assertThat(updated.fullName()).isEqualTo("Nimal K. Perera");
        assertThat(updated.email()).isEqualTo("nimal.k@ou.ac.lk");
        assertThat(updated.programme()).isEqualTo("BSc SE");
    }

    @Test
    void deleteRemovesStudent() {
        Student existing = student(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        service.delete(1L);

        verify(repository).delete(existing);
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(repository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(5L)).isInstanceOf(StudentNotFoundException.class);
    }
}
