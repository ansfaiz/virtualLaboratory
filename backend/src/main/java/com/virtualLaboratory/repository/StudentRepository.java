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
    List<Student> findBySectionId(Long sectionId);
    List<Student> findByBatchId(Long batchId);
    Optional<Student> findByUserEmail(String email);
    List<Student> findByIdIn(Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Student s WHERE s.id = :id")
    Optional<Student> findLockedById(@Param("id") Long id);

    @Query("SELECT s.section.id, COUNT(s) FROM Student s WHERE s.section.id IN :sectionIds GROUP BY s.section.id")
    List<Object[]> countBySectionIds(@Param("sectionIds") Collection<Long> sectionIds);

    @Query("SELECT s.batch.id, COUNT(s) FROM Student s WHERE s.batch.id IN :batchIds GROUP BY s.batch.id")
    List<Object[]> countByBatchIds(@Param("batchIds") Collection<Long> batchIds);
}
