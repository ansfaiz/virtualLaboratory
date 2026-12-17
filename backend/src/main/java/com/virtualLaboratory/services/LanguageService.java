package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.language.LanguageCreateRequest;
import com.virtualLaboratory.dto.language.LanguageDTO;
import com.virtualLaboratory.dto.language.LanguageUpdateRequest;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.mapper.LanguageMapper;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class LanguageService {
    private final ProgrammingLanguageRepository languageRepository;
    private final AssignmentRepository assignmentRepository;
    private final LanguageMapper languageMapper;

    public LanguageService(ProgrammingLanguageRepository languageRepository,
                           AssignmentRepository assignmentRepository,
                           LanguageMapper languageMapper) {
        this.languageRepository = languageRepository;
        this.assignmentRepository = assignmentRepository;
        this.languageMapper = languageMapper;
    }

    @Transactional(readOnly = true)
    public List<LanguageDTO> getAll() {
        return languageRepository.findAll().stream().map(languageMapper::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public LanguageDTO getById(Long id) {
        return languageMapper.toDto(languageRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Language not found")));
    }

    @Transactional
    public LanguageDTO create(LanguageCreateRequest request) {
        if (languageRepository.existsByNameIgnoreCaseAndVersionIgnoreCase(request.name().trim(), request.version().trim())) {
            throw new ConflictException("Language with the same name and version already exists");
        }
        ProgrammingLanguage language = languageMapper.toEntity(request);
        return languageMapper.toDto(languageRepository.save(language));
    }

    @Transactional
    public LanguageDTO update(Long id, LanguageUpdateRequest request) {
        ProgrammingLanguage language = languageRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Language not found"));
        String nextVersion = request.version() != null ? request.version().trim() : language.getVersion();
        if (languageRepository.existsByNameIgnoreCaseAndVersionIgnoreCaseAndIdNot(language.getName(), nextVersion, id)) {
            throw new ConflictException("Language with the same name and version already exists");
        }
        languageMapper.updateEntity(language, request);
        return languageMapper.toDto(languageRepository.save(language));
    }

    @Transactional
    public void delete(Long id) {
        if (!languageRepository.existsById(id)) {
            throw new ResourceNotFoundException("Language not found");
        }
        if (!assignmentRepository.findByLanguageId(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Language is referenced by assignments");
        }
        languageRepository.deleteById(id);
    }
}
