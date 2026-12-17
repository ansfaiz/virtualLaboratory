package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    Optional<Assignment> findByIdAndCollegeId(Long id, Long collegeId);

    List<Assignment> findByTeacherIdAndCollegeId(Long teacherId, Long collegeId);

    List<Assignment> findByLanguageId(Long languageId);

    boolean existsByTeacherIdAndCollegeId(Long teacherId, Long collegeId);

    @Query("SELECT DISTINCT asg.assignment FROM AssignmentSection asg WHERE asg.college.id = :collegeId AND asg.section.id = :sectionId")
    List<Assignment> findBySectionIdAndCollegeId(@Param("sectionId") Long sectionId, @Param("collegeId") Long collegeId);

    @Query("""
        SELECT a FROM Assignment a
        LEFT JOIN a.teacher t
        WHERE a.college.id = :collegeId
          AND (:teacherId IS NULL OR t.id = :teacherId)
          AND (:status IS NULL OR a.status = :status)
          AND (:sectionId IS NULL OR EXISTS (
              SELECT 1 FROM AssignmentSection asg
              WHERE asg.assignment = a AND asg.section.id = :sectionId AND asg.college.id = :collegeId
          ))
        """)
    Page<Assignment> findFilteredByCollegeId(
        @Param("collegeId") Long collegeId,
        @Param("teacherId") Long teacherId,
        @Param("status") Assignment.Status status,
        @Param("sectionId") Long sectionId,
        Pageable pageable
    );
}
