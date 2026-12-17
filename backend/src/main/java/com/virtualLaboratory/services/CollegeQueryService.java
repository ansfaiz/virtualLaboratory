package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.college.ApprovedCollegeDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.repository.CollegeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CollegeQueryService {
    private final CollegeRepository collegeRepository;

    public CollegeQueryService(CollegeRepository collegeRepository) {
        this.collegeRepository = collegeRepository;
    }

    @Transactional(readOnly = true)
    public Page<ApprovedCollegeDTO> getApprovedColleges(String q, Pageable pageable) {
        String search = q != null ? q.trim() : null;
        return collegeRepository.searchByStatus(College.Status.ACTIVE, search, pageable)
            .map(c -> new ApprovedCollegeDTO(c.getId(), c.getName(), c.getCode()));
    }
}
