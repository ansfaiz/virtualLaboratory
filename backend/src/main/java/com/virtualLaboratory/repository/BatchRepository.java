package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BatchRepository extends JpaRepository<Batch, Long> {

    List<Batch> findByCollegeId(Long collegeId);

    Optional<Batch> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Batch b WHERE b.id = :id AND b.college.id = :collegeId")
    Optional<Batch> findLockedByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);

    boolean existsByCollegeIdAndNameIgnoreCaseAndYear(Long collegeId, String name, Integer year);

    boolean existsByCollegeIdAndNameIgnoreCaseAndYearAndIdNot(Long collegeId, String name, Integer year, Long id);

    long countByCollegeId(Long collegeId);
}
