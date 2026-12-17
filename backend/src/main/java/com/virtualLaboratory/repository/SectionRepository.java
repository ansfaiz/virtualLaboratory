package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.academicStructureEntities.Section;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SectionRepository extends JpaRepository<Section, Long> {

    Optional<Section> findByIdAndCollegeId(Long id, Long collegeId);

    List<Section> findByIdInAndCollegeId(Collection<Long> ids, Long collegeId);

    Page<Section> findByCollegeId(Long collegeId, Pageable pageable);

    Page<Section> findByCollegeIdAndBatchId(Long collegeId, Long batchId, Pageable pageable);

    Page<Section> findByCollegeIdAndTeacherId(Long collegeId, Long teacherId, Pageable pageable);

    Page<Section> findByCollegeIdAndBatchIdAndTeacherId(Long collegeId, Long batchId, Long teacherId, Pageable pageable);

    boolean existsByTeacherIdAndCollegeId(Long teacherId, Long collegeId);

    boolean existsByBatchIdAndCollegeId(Long batchId, Long collegeId);

    @Query("SELECT s.batch.id, s.id FROM Section s WHERE s.college.id = :collegeId AND s.batch.id IN :batchIds")
    List<Object[]> findSectionIdsByBatchIdsAndCollegeId(@Param("collegeId") Long collegeId, @Param("batchIds") Collection<Long> batchIds);

    long countByCollegeId(Long collegeId);
}
