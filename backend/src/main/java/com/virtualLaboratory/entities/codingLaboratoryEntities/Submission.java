package com.virtualLaboratory.entities.codingLaboratoryEntities;

import com.virtualLaboratory.entities.academics.Student;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
    @ManyToOne
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;
    @ManyToOne
    @JoinColumn(name = "student_user_id")
    private Student student;
    @Column(columnDefinition = "LONGTEXT")
    private String code;
    private Instant submitAt;
    private Integer marks;
    private String feedback;
    @Column(columnDefinition = "LONGTEXT")
    private String stdout;
    @Column(columnDefinition = "LONGTEXT")
    private String stderr;
    private Integer exitCode;
    private Long executionMs;
    @Enumerated(EnumType.STRING)
    private Status status = Status.SUBMITTED;

    public enum Status {
        SUBMITTED,
        GRADED
    }
}
