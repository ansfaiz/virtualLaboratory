package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.academics.Student;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByIdAndCollegeId(Long id, Long collegeId);

    List<Student> findBySectionIdAndCollegeId(Long sectionId, Long collegeId);

    List<Student> findByBatchIdAndCollegeId(Long batchId, Long collegeId);

    List<Student> findByIdInAndCollegeId(Collection<Long> ids, Long collegeId);

    @Query("SELECT s FROM Student s LEFT JOIN FETCH s.department LEFT JOIN FETCH s.batch WHERE s.id IN :ids AND s.college.id = :collegeId")
    List<Student> findWithDetailsByIdInAndCollegeId(@Param("ids") Collection<Long> ids, @Param("collegeId") Long collegeId);

    @Query("SELECT s FROM Student s LEFT JOIN FETCH s.department LEFT JOIN FETCH s.batch WHERE s.id = :id AND s.college.id = :collegeId")
    Optional<Student> findWithDetailsByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Student s WHERE s.id = :id AND s.college.id = :collegeId")
    Optional<Student> findLockedByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);

    @Query("SELECT s.section.id, COUNT(s) FROM Student s WHERE s.college.id = :collegeId AND s.section.id IN :sectionIds GROUP BY s.section.id")
    List<Object[]> countBySectionIdsAndCollegeId(@Param("collegeId") Long collegeId, @Param("sectionIds") Collection<Long> sectionIds);

    @Query("SELECT s.batch.id, COUNT(s) FROM Student s WHERE s.college.id = :collegeId AND s.batch.id IN :batchIds GROUP BY s.batch.id")
    List<Object[]> countByBatchIdsAndCollegeId(@Param("collegeId") Long collegeId, @Param("batchIds") Collection<Long> batchIds);

    @Query("SELECT s.department.id, COUNT(s) FROM Student s WHERE s.college.id = :collegeId AND s.department.id IN :departmentIds GROUP BY s.department.id")
    List<Object[]> countByDepartmentIdsAndCollegeId(@Param("collegeId") Long collegeId, @Param("departmentIds") Collection<Long> departmentIds);

    boolean existsByCollegeIdAndRollNumberIgnoreCase(Long collegeId, String rollNumber);

    boolean existsByDepartmentIdAndCollegeId(Long departmentId, Long collegeId);

    long countByCollegeId(Long collegeId);
}
