package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.batch.BatchCreateRequest;
import com.virtualLaboratory.dto.batch.BatchDTO;
import com.virtualLaboratory.dto.batch.BatchUpdateRequest;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.exception.ConflictException;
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
    private final CurrentUserService currentUserService;
    private final BatchMapper batchMapper;

    public BatchService(BatchRepository batchRepository,
                        StudentRepository studentRepository,
                        SectionRepository sectionRepository,
                        CurrentUserService currentUserService,
                        BatchMapper batchMapper) {
        this.batchRepository = batchRepository;
        this.studentRepository = studentRepository;
        this.sectionRepository = sectionRepository;
        this.currentUserService = currentUserService;
        this.batchMapper = batchMapper;
    }

    @Transactional(readOnly = true)
    public List<BatchDTO> getAll() {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        List<Batch> batches = batchRepository.findByCollegeId(collegeId);
        if (batches.isEmpty()) {
            return List.of();
        }
        List<Long> batchIds = batches.stream().map(Batch::getId).toList();
        Map<Long, Integer> countsByBatchId = new HashMap<>();
        for (Object[] row : studentRepository.countByBatchIdsAndCollegeId(collegeId, batchIds)) {
            countsByBatchId.put((Long) row[0], ((Number) row[1]).intValue());
        }
        Map<Long, List<Long>> sectionIdsByBatchId = new HashMap<>();
        for (Object[] row : sectionRepository.findSectionIdsByBatchIdsAndCollegeId(collegeId, batchIds)) {
            Long batchId = (Long) row[0];
            Long sectionId = (Long) row[1];
            sectionIdsByBatchId.computeIfAbsent(batchId, k -> new ArrayList<>()).add(sectionId);
        }
        return batches.stream()
            .map(batch -> {
                List<Long> sectionIds = sectionIdsByBatchId.getOrDefault(batch.getId(), List.of());
                return new BatchDTO(
                    batch.getId(),
                    collegeId,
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
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Batch batch = batchRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        return batchMapper.toDto(batch, studentRepository.findByBatchIdAndCollegeId(batch.getId(), collegeId).size());
    }

    @Transactional
    public BatchDTO create(BatchCreateRequest request) {
        College college = currentUserService.requireCurrentCollege();
        String trimmedName = request.name().trim();
        if (batchRepository.existsByCollegeIdAndNameIgnoreCaseAndYear(college.getId(), trimmedName, request.year())) {
            throw new ConflictException("Batch with the same name and year already exists in this college");
        }
        Batch batch = batchMapper.toEntity(request, college);
        Batch saved = batchRepository.save(batch);
        return batchMapper.toDto(saved, 0);
    }

    @Transactional
    public BatchDTO update(Long id, BatchUpdateRequest request) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Batch batch = batchRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        String nextName = request.name() != null ? request.name().trim() : batch.getName();
        Integer nextYear = request.year() != null ? request.year() : batch.getYear();
        if (batchRepository.existsByCollegeIdAndNameIgnoreCaseAndYearAndIdNot(collegeId, nextName, nextYear, id)) {
            throw new ConflictException("Batch with the same name and year already exists in this college");
        }
        batchMapper.updateEntity(batch, request);
        Batch saved = batchRepository.save(batch);
        return batchMapper.toDto(saved, studentRepository.findByBatchIdAndCollegeId(saved.getId(), collegeId).size());
    }

    @Transactional
    public void delete(Long id) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Batch batch = batchRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        if (!studentRepository.findByBatchIdAndCollegeId(id, collegeId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Batch has enrolled students");
        }
        if (sectionRepository.existsByBatchIdAndCollegeId(id, collegeId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Batch has existing sections");
        }
        batchRepository.delete(batch);
    }
}
