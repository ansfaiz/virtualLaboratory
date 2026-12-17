package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.DeanAppointment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeanAppointmentRepository extends JpaRepository<DeanAppointment, Long> {

    boolean existsByCollegeIdAndUserIdAndActiveTrue(Long collegeId, Long userId);

    boolean existsByUserId(Long userId);

    boolean existsByAppointedByIdOrRevokedById(Long appointedById, Long revokedById);

    Optional<DeanAppointment> findFirstByCollegeIdAndActiveTrue(Long collegeId);

    Optional<DeanAppointment> findFirstByCollegeIdAndUserIdAndActiveTrue(Long collegeId, Long userId);

    List<DeanAppointment> findByCollegeIdOrderByAppointedAtDesc(Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DeanAppointment d WHERE d.college.id = :collegeId AND d.active = true")
    List<DeanAppointment> findActiveByCollegeIdForUpdate(@Param("collegeId") Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DeanAppointment d WHERE d.user.id = :userId AND d.active = true")
    List<DeanAppointment> findActiveByUserIdForUpdate(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DeanAppointment d WHERE d.id = :id")
    Optional<DeanAppointment> findLockedById(@Param("id") Long id);
}
