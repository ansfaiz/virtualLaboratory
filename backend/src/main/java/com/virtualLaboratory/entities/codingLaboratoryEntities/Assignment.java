package com.virtualLaboratory.entities.codingLaboratoryEntities;

import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Teacher;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "assignments")
public class Assignment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    @Column(columnDefinition = "LONGTEXT")
    private String description;
    @Column(columnDefinition = "LONGTEXT")
    private String starterCode;
    @ManyToOne
    @JoinColumn(name = "teacher_user_id")
    private Teacher teacher;
    @ManyToOne
    @JoinColumn(name = "language_id")
    private ProgrammingLanguage language;
    private Instant dueDate;
    private Integer maxScore = 100;
    @Enumerated(EnumType.STRING)
    private Status status = Status.DRAFT;
    @ManyToMany
    @JoinTable(
        name = "assignment_sections",
        joinColumns = @JoinColumn(name = "assignment_id"),
        inverseJoinColumns = @JoinColumn(name = "section_id")
    )
    private java.util.List<Section> sections;

    public enum Status {
        DRAFT,
        PUBLISHED
    }

}
