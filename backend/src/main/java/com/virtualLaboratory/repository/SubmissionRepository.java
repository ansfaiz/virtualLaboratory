package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {
    List<Submission> findByAssignmentId(Long assignmentId);
    List<Submission> findByStudentId(Long studentId);
    boolean existsByStudentId(Long studentId);
    List<Submission> findByAssignmentTeacherId(Long teacherId);
    List<Submission> findByAssignmentIdAndStatus(Long assignmentId, Submission.Status status);
    Optional<Submission> findFirstByAssignmentIdAndStudentIdOrderByIdDesc(Long assignmentId, Long studentId);
    List<Submission> findAllByAssignmentIdAndStudentIdOrderByIdDesc(Long assignmentId, Long studentId);
    boolean existsByAssignmentIdAndStatusAndMarksGreaterThan(
        Long assignmentId,
        Submission.Status status,
        Integer marks
    );

    @Query("""
        SELECT s FROM Submission s
        JOIN FETCH s.assignment a
        LEFT JOIN FETCH a.language
        JOIN FETCH s.student st
        WHERE a.id IN :assignmentIds
          AND st.section.id = :sectionId
        """)
    List<Submission> findByAssignmentIdInAndStudentSectionId(
        @Param("assignmentIds") Collection<Long> assignmentIds,
        @Param("sectionId") Long sectionId
    );

    @Query("""
        SELECT s FROM Submission s
        LEFT JOIN s.assignment a
        LEFT JOIN a.teacher t
        LEFT JOIN s.student st
        LEFT JOIN st.section sec
        WHERE (:teacherId IS NULL OR t.id = :teacherId)
          AND (:assignmentId IS NULL OR a.id = :assignmentId)
          AND (:status IS NULL OR s.status = :status)
          AND (:sectionId IS NULL OR sec.id = :sectionId)
        """)
    Page<Submission> findFiltered(
        @Param("teacherId") Long teacherId,
        @Param("assignmentId") Long assignmentId,
        @Param("status") Submission.Status status,
        @Param("sectionId") Long sectionId,
        Pageable pageable
    );
}
