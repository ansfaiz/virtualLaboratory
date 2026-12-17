package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.codingLaboratoryEntities.AssignmentSection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AssignmentSectionRepository extends JpaRepository<AssignmentSection, Long> {

    List<AssignmentSection> findByAssignmentIdAndCollegeId(Long assignmentId, Long collegeId);

    List<AssignmentSection> findBySectionIdAndCollegeId(Long sectionId, Long collegeId);

    boolean existsByAssignmentIdAndSectionId(Long assignmentId, Long sectionId);

    boolean existsBySectionIdAndCollegeId(Long sectionId, Long collegeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AssignmentSection a WHERE a.assignment.id = :assignmentId AND a.college.id = :collegeId")
    void deleteByAssignmentIdAndCollegeId(@Param("assignmentId") Long assignmentId, @Param("collegeId") Long collegeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AssignmentSection a WHERE a.assignment.id = :assignmentId AND a.section.id = :sectionId AND a.college.id = :collegeId")
    void deleteByAssignmentIdAndSectionIdAndCollegeId(
        @Param("assignmentId") Long assignmentId,
        @Param("sectionId") Long sectionId,
        @Param("collegeId") Long collegeId
    );
}
