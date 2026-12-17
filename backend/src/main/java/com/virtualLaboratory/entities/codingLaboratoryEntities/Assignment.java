package com.virtualLaboratory.entities.codingLaboratoryEntities;

import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Teacher;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "assignments")
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "college_id", nullable = false)
    private College college;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String description;

    @Column(name = "starter_code", columnDefinition = "LONGTEXT")
    private String starterCode;

    @ManyToOne
    @JoinColumn(name = "teacher_user_id", nullable = false)
    private Teacher teacher;

    @ManyToOne
    @JoinColumn(name = "language_id", nullable = false)
    private ProgrammingLanguage language;

    @Column(name = "due_date")
    private Instant dueDate;

    @Column(name = "max_score", nullable = false)
    private Integer maxScore = 100;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 32)
    private Status status = Status.DRAFT;

    @OneToMany(mappedBy = "assignment")
    private List<AssignmentSection> assignmentSections = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        if (maxScore == null) {
            maxScore = 100;
        }
        if (status == null) {
            status = Status.DRAFT;
        }
        if (college == null && teacher != null) {
            college = teacher.getCollege();
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public List<Section> getSections() {
        if (assignmentSections == null) {
            return List.of();
        }
        return assignmentSections.stream()
            .map(AssignmentSection::getSection)
            .toList();
    }

    public enum Status {
        DRAFT,
        PUBLISHED
    }
}
