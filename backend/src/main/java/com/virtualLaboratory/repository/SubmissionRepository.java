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

    Optional<Submission> findByIdAndCollegeId(Long id, Long collegeId);

    List<Submission> findByAssignmentIdAndCollegeId(Long assignmentId, Long collegeId);

    List<Submission> findByStudentIdAndCollegeId(Long studentId, Long collegeId);

    boolean existsByStudentIdAndCollegeId(Long studentId, Long collegeId);

    boolean existsByAssignmentIdAndCollegeId(Long assignmentId, Long collegeId);

    List<Submission> findByAssignmentTeacherIdAndCollegeId(Long teacherId, Long collegeId);

    Optional<Submission> findFirstByAssignmentIdAndStudentIdAndCollegeIdOrderByIdDesc(
        Long assignmentId,
        Long studentId,
        Long collegeId
    );

    List<Submission> findAllByAssignmentIdAndStudentIdAndCollegeIdOrderByIdDesc(
        Long assignmentId,
        Long studentId,
        Long collegeId
    );

    boolean existsByAssignmentIdAndCollegeIdAndStatusAndMarksGreaterThan(
        Long assignmentId,
        Long collegeId,
        Submission.Status status,
        Integer marks
    );

    long countByCollegeId(Long collegeId);

    @Query("""
        SELECT s FROM Submission s
        JOIN FETCH s.assignment a
        LEFT JOIN FETCH a.language
        JOIN FETCH s.student st
        WHERE s.college.id = :collegeId
          AND a.id IN :assignmentIds
          AND st.section.id = :sectionId
        """)
    List<Submission> findByAssignmentIdInAndStudentSectionIdAndCollegeId(
        @Param("collegeId") Long collegeId,
        @Param("assignmentIds") Collection<Long> assignmentIds,
        @Param("sectionId") Long sectionId
    );

    @Query("""
        SELECT s FROM Submission s
        LEFT JOIN s.assignment a
        LEFT JOIN a.teacher t
        LEFT JOIN s.student st
        LEFT JOIN st.section sec
        WHERE s.college.id = :collegeId
          AND (:teacherId IS NULL OR t.id = :teacherId)
          AND (:assignmentId IS NULL OR a.id = :assignmentId)
          AND (:status IS NULL OR s.status = :status)
          AND (:sectionId IS NULL OR sec.id = :sectionId)
        """)
    Page<Submission> findFilteredByCollegeId(
        @Param("collegeId") Long collegeId,
        @Param("teacherId") Long teacherId,
        @Param("assignmentId") Long assignmentId,
        @Param("status") Submission.Status status,
        @Param("sectionId") Long sectionId,
        Pageable pageable
    );
}
