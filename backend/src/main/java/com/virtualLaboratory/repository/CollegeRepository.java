package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.College;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CollegeRepository extends JpaRepository<College, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByOfficialEmailIgnoreCase(String officialEmail);

    Optional<College> findByCodeIgnoreCase(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM College c WHERE c.id = :id")
    Optional<College> findLockedById(@Param("id") Long id);

    Page<College> findByStatus(College.Status status, Pageable pageable);

    @Query("""
        SELECT c FROM College c
        WHERE c.status = :status
          AND (:q IS NULL OR :q = ''
               OR LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(c.code) LIKE LOWER(CONCAT('%', :q, '%')))
        """)
    Page<College> searchByStatus(@Param("status") College.Status status, @Param("q") String q, Pageable pageable);

    long countByStatus(College.Status status);

    boolean existsByApprovedById(Long approvedById);
}
