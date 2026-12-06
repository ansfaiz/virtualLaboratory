package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.academicStructureEntities.Section;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SectionRepository extends JpaRepository<Section, Long> {
    List<Section> findByBatchId(Long batchId);
    List<Section> findByTeacherId(Long teacherId);
    List<Section> findByBatchIdAndTeacherId(Long batchId, Long teacherId);
    Page<Section> findByBatchId(Long batchId, Pageable pageable);
    Page<Section> findByTeacherId(Long teacherId, Pageable pageable);
    Page<Section> findByBatchIdAndTeacherId(Long batchId, Long teacherId, Pageable pageable);
    boolean existsByTeacherId(Long teacherId);

    @Query("SELECT s.batch.id, s.id FROM Section s WHERE s.batch.id IN :batchIds")
    List<Object[]> findSectionIdsByBatchIds(@Param("batchIds") Collection<Long> batchIds);
}
