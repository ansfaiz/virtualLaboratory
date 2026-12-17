package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BatchRepository extends JpaRepository<Batch, Long> {

    List<Batch> findByCollegeId(Long collegeId);

    Optional<Batch> findByIdAndCollegeId(Long id, Long collegeId);

    boolean existsByCollegeIdAndNameIgnoreCaseAndYear(Long collegeId, String name, Integer year);

    boolean existsByCollegeIdAndNameIgnoreCaseAndYearAndIdNot(Long collegeId, String name, Integer year, Long id);

    long countByCollegeId(Long collegeId);
}
