package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.academicStructureEntities.Department;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    List<Department> findByCollegeIdOrderByNameAsc(Long collegeId);

    Optional<Department> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Department d WHERE d.id = :id AND d.college.id = :collegeId")
    Optional<Department> findLockedByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);

    @Query("""
        SELECT d FROM Department d
        WHERE d.college.id = :collegeId
          AND d.active = true
          AND (:q IS NULL OR :q = ''
               OR LOWER(d.name) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(d.code) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY d.name ASC
        """)
    List<Department> searchActiveByCollegeId(@Param("collegeId") Long collegeId, @Param("q") String q);

    boolean existsByCollegeIdAndCodeIgnoreCase(Long collegeId, String code);

    boolean existsByCollegeIdAndNameIgnoreCase(Long collegeId, String name);

    boolean existsByCollegeIdAndCodeIgnoreCaseAndIdNot(Long collegeId, String code, Long id);

    boolean existsByCollegeIdAndNameIgnoreCaseAndIdNot(Long collegeId, String name, Long id);

    long countByCollegeId(Long collegeId);
}
