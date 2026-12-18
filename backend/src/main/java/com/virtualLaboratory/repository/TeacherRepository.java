package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.academics.Teacher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    Optional<Teacher> findByIdAndCollegeId(Long id, Long collegeId);

    @Query("SELECT t FROM Teacher t LEFT JOIN FETCH t.department WHERE t.id = :id AND t.college.id = :collegeId")
    Optional<Teacher> findWithDepartmentByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);

    @Query("SELECT t FROM Teacher t LEFT JOIN FETCH t.department WHERE t.id IN :ids AND t.college.id = :collegeId")
    List<Teacher> findWithDepartmentByIdInAndCollegeId(@Param("ids") Collection<Long> ids, @Param("collegeId") Long collegeId);

    Optional<Teacher> findByUserEmailAndCollegeId(String email, Long collegeId);

    boolean existsByCollegeIdAndEmployeeIdIgnoreCase(Long collegeId, String employeeId);

    boolean existsByDepartmentIdAndCollegeId(Long departmentId, Long collegeId);

    @Query("SELECT t.department.id, COUNT(t) FROM Teacher t WHERE t.college.id = :collegeId AND t.department.id IN :departmentIds GROUP BY t.department.id")
    List<Object[]> countByDepartmentIdsAndCollegeId(@Param("collegeId") Long collegeId, @Param("departmentIds") Collection<Long> departmentIds);

    long countByCollegeId(Long collegeId);
}
