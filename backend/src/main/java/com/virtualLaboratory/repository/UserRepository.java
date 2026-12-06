package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserRepository extends JpaRepository<User, Long> {
    User findByUsername(String username);
    User findByEmail(String email);
    /** Database-level role filter — used by getUsers to produce correct pagination totals. */
    Page<User> findByRole(User.Role role, Pageable pageable);
    @Query("SELECT u FROM User u WHERE u.id IN (SELECT s.id FROM Student s WHERE s.batch.id = :batchId) AND (:role IS NULL OR u.role = :role)")
    Page<User> findByBatchIdAndOptionalRole(@Param("batchId") Long batchId, @Param("role") User.Role role, Pageable pageable);
    long countByRole(User.Role role);
    long countByRoleAndActiveTrue(User.Role role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.role = :role AND u.active = true ORDER BY u.id ASC")
    List<User> findActiveByRoleForUpdate(@Param("role") User.Role role);
}
