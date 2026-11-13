package lk.ac.ou.eei6369.studentapi.student;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StudentControllerTest {

    private StudentService service;
    private StudentController controller;

    private final StudentRequest request =
            new StudentRequest("S12345", "Nimal Perera", "nimal@ou.ac.lk", "BSc Software Engineering");
    private final StudentResponse response =
            new StudentResponse(1L, "S12345", "Nimal Perera", "nimal@ou.ac.lk", "BSc Software Engineering", Instant.now());

    @BeforeEach
    void setUp() {
        service = mock(StudentService.class);
        controller = new StudentController(service);
    }

    @Test
    void listReturnsAllStudents() {
        when(service.findAll()).thenReturn(List.of(response));

        assertThat(controller.list()).containsExactly(response);
    }

    @Test
    void getReturnsOneStudent() {
        when(service.findById(1L)).thenReturn(response);

        assertThat(controller.get(1L)).isEqualTo(response);
    }

    @Test
    void createReturns201WithLocation() {
        when(service.create(request)).thenReturn(response);

        ResponseEntity<StudentResponse> result = controller.create(request);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getHeaders().getLocation()).hasToString("/api/students/1");
        assertThat(result.getBody()).isEqualTo(response);
    }

    @Test
    void updateReturnsUpdatedStudent() {
        when(service.update(1L, request)).thenReturn(response);

        assertThat(controller.update(1L, request)).isEqualTo(response);
    }

    @Test
    void deleteReturns204() {
        ResponseEntity<Void> result = controller.delete(1L);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(service).delete(1L);
    }
}
