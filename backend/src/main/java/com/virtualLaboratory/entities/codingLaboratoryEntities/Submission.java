package com.virtualLaboratory.entities.codingLaboratoryEntities;

import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.academics.Student;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
    name = "submissions",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_submission_assignment_student",
        columnNames = {"assignment_id", "student_user_id"}
    )
)
public class Submission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "college_id", nullable = false)
    private College college;

    @ManyToOne
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;

    @ManyToOne
    @JoinColumn(name = "student_user_id", nullable = false)
    private Student student;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String code;

    @Column(name = "submit_at", nullable = false)
    private Instant submitAt;

    private Integer marks;

    @Column(length = 2000)
    private String feedback;

    @Column(columnDefinition = "LONGTEXT")
    private String stdout;

    @Column(columnDefinition = "LONGTEXT")
    private String stderr;

    @Column(name = "exit_code")
    private Integer exitCode;

    @Column(name = "execution_ms")
    private Long executionMs;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 32)
    private Status status = Status.SUBMITTED;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (submitAt == null) {
            submitAt = now;
        }
        updatedAt = now;
        if (status == null) {
            status = Status.SUBMITTED;
        }
        if (college == null && assignment != null) {
            college = assignment.getCollege();
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public enum Status {
        SUBMITTED,
        GRADED
    }
}
