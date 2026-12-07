package com.virtualLaboratory.entities.codingLaboratoryEntities;

import com.virtualLaboratory.entities.academics.Student;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Submission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;
    @ManyToOne
    @JoinColumn(name = "student_id")
    private Student student;
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String code;
    private LocalDateTime submitAt;
    private Integer marks;
    private String feedback;
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String stdout;
    @Lob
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
