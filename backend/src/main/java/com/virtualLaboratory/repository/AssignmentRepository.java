package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    List<Assignment> findByTeacherId(Long teacherId);
    List<Assignment> findByTeacherIdAndStatus(Long teacherId, Assignment.Status status);
    List<Assignment> findByStatus(Assignment.Status status);
    List<Assignment> findBySectionsId(Long sectionId);
    List<Assignment> findByLanguageId(Long languageId);
    boolean existsByTeacherId(Long teacherId);

    @Query("""
        SELECT a FROM Assignment a
        LEFT JOIN a.teacher t
        WHERE (:teacherId IS NULL OR t.id = :teacherId)
          AND (:status IS NULL OR a.status = :status)
          AND (:sectionId IS NULL OR EXISTS (SELECT 1 FROM a.sections s WHERE s.id = :sectionId))
        """)
    Page<Assignment> findFiltered(
        @Param("teacherId") Long teacherId,
        @Param("status") Assignment.Status status,
        @Param("sectionId") Long sectionId,
        Pageable pageable
    );
}
