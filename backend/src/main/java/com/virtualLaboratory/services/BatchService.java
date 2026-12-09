package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.batch.BatchCreateRequest;
import com.virtualLaboratory.dto.batch.BatchDTO;
import com.virtualLaboratory.dto.batch.BatchUpdateRequest;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.mapper.BatchMapper;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class BatchService {
    private final BatchRepository batchRepository;
    private final StudentRepository studentRepository;
    private final SectionRepository sectionRepository;
    private final BatchMapper batchMapper;

    public BatchService(BatchRepository batchRepository,
                        StudentRepository studentRepository,
                        SectionRepository sectionRepository,
                        BatchMapper batchMapper) {
        this.batchRepository = batchRepository;
        this.studentRepository = studentRepository;
        this.sectionRepository = sectionRepository;
        this.batchMapper = batchMapper;
    }

    @Transactional(readOnly = true)
    public List<BatchDTO> getAll() {
        List<Batch> batches = batchRepository.findAll();
        if (batches.isEmpty()) {
            return List.of();
        }
        List<Long> batchIds = batches.stream().map(Batch::getId).toList();
        Map<Long, Integer> countsByBatchId = new HashMap<>();
        for (Object[] row : studentRepository.countByBatchIds(batchIds)) {
            countsByBatchId.put((Long) row[0], ((Number) row[1]).intValue());
        }
        Map<Long, List<Long>> sectionIdsByBatchId = new HashMap<>();
        for (Object[] row : sectionRepository.findSectionIdsByBatchIds(batchIds)) {
            Long batchId = (Long) row[0];
            Long sectionId = (Long) row[1];
            sectionIdsByBatchId.computeIfAbsent(batchId, k -> new ArrayList<>()).add(sectionId);
        }
        return batches.stream()
            .map(batch -> {
                List<Long> sectionIds = sectionIdsByBatchId.getOrDefault(batch.getId(), List.of());
                return new BatchDTO(
                    batch.getId(),
                    batch.getName(),
                    batch.getYear(),
                    batch.getStartDate(),
                    sectionIds.size(),
                    countsByBatchId.getOrDefault(batch.getId(), 0),
                    sectionIds
                );
            })
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public BatchDTO getById(Long id) {
        Batch batch = batchRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        return batchMapper.toDto(batch, studentRepository.findByBatchId(batch.getId()).size());
    }

    @Transactional
    public BatchDTO create(BatchCreateRequest request) {
        Batch batch = batchMapper.toEntity(request);
        Batch saved = batchRepository.save(batch);
        return batchMapper.toDto(saved, 0);
    }

    @Transactional
    public BatchDTO update(Long id, BatchUpdateRequest request) {
        Batch batch = batchRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        batchMapper.updateEntity(batch, request);
        Batch saved = batchRepository.save(batch);
        return batchMapper.toDto(saved, studentRepository.findByBatchId(saved.getId()).size());
    }

    @Transactional
    public void delete(Long id) {
        Batch batch = batchRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        if (!studentRepository.findByBatchId(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Batch has enrolled students");
        }
        batchRepository.delete(batch);
    }
}
