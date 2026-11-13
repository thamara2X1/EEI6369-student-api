package lk.ac.ou.eei6369.studentapi.student;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "students")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20, unique = true)
    private String registrationNo;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 150, unique = true)
    private String email;

    @Column(nullable = false, length = 100)
    private String programme;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Student() {
        // required by JPA
    }

    public Student(String registrationNo, String fullName, String email, String programme) {
        this.registrationNo = registrationNo;
        this.fullName = fullName;
        this.email = email;
        this.programme = programme;
    }

    public void updateFrom(StudentRequest request) {
        this.registrationNo = request.registrationNo();
        this.fullName = request.fullName();
        this.email = request.email();
        this.programme = request.programme();
    }

    public Long getId() {
        return id;
    }

    void setId(Long id) {
        this.id = id;
    }

    public String getRegistrationNo() {
        return registrationNo;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getProgramme() {
        return programme;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
