package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.CollegeRegistrationRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CollegeRegistrationRequestRepository extends JpaRepository<CollegeRegistrationRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM CollegeRegistrationRequest r WHERE r.id = :id")
    Optional<CollegeRegistrationRequest> findLockedById(@Param("id") Long id);

    Page<CollegeRegistrationRequest> findByStatus(CollegeRegistrationRequest.Status status, Pageable pageable);

    boolean existsByCollegeCodeIgnoreCaseAndStatus(String collegeCode, CollegeRegistrationRequest.Status status);

    @Query("""
        SELECT r.id FROM CollegeRegistrationRequest r
        WHERE r.status = :status
          AND r.expiresAt IS NOT NULL
          AND r.expiresAt < :now
        ORDER BY r.id ASC
        """)
    List<Long> findExpiredPendingIds(
        @Param("status") CollegeRegistrationRequest.Status status,
        @Param("now") Instant now,
        Pageable pageable
    );

    long countByStatus(CollegeRegistrationRequest.Status status);

    boolean existsByReviewedById(Long reviewedById);
}
