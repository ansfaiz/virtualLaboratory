package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    User findByEmail(String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.college WHERE LOWER(u.email) = LOWER(:email)")
    Optional<User> findWithCollegeByEmailIgnoreCase(@Param("email") String email);

    Optional<User> findByIdAndCollegeId(Long id, Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findLockedById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id AND u.college.id = :collegeId")
    Optional<User> findLockedByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);

    Page<User> findByCollegeId(Long collegeId, Pageable pageable);

    Page<User> findByCollegeIdAndRole(Long collegeId, User.Role role, Pageable pageable);

    @Query("""
        SELECT u FROM User u
        WHERE u.college.id = :collegeId
          AND u.id IN (
              SELECT s.id FROM Student s WHERE s.college.id = :collegeId AND s.batch.id = :batchId
          )
          AND (:role IS NULL OR u.role = :role)
        """)
    Page<User> findByCollegeIdAndBatchIdAndOptionalRole(
        @Param("collegeId") Long collegeId,
        @Param("batchId") Long batchId,
        @Param("role") User.Role role,
        Pageable pageable
    );

    List<User> findByRole(User.Role role);

    long countByRole(User.Role role);

    long countByRoleAndAccountStatus(User.Role role, User.AccountStatus accountStatus);

    long countByCollegeId(Long collegeId);

    long countByCollegeIdAndRole(Long collegeId, User.Role role);

    long countByCollegeIdAndRoleInAndAccountStatus(
        Long collegeId,
        Collection<User.Role> roles,
        User.AccountStatus accountStatus
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.role = :role AND u.accountStatus = :accountStatus ORDER BY u.id ASC")
    List<User> findByRoleAndAccountStatusForUpdate(
        @Param("role") User.Role role,
        @Param("accountStatus") User.AccountStatus accountStatus
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE User u SET u.tokenVersion = u.tokenVersion + 1 WHERE u.college.id = :collegeId")
    int incrementTokenVersionByCollegeId(@Param("collegeId") Long collegeId);

    boolean existsByReviewedById(Long reviewedById);

    @Query("""
        SELECT u FROM User u
        LEFT JOIN Student s ON s.id = u.id
        LEFT JOIN Teacher t ON t.id = u.id
        WHERE u.college.id = :collegeId
          AND u.role IN :roles
          AND (:status IS NULL OR u.accountStatus = :status)
          AND (:departmentId IS NULL OR s.department.id = :departmentId OR t.department.id = :departmentId)
          AND (:q IS NULL OR :q = ''
               OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(s.rollNumber) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(t.employeeId) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY u.createdAt DESC, u.id DESC
        """)
    Page<User> searchRegistrations(
        @Param("collegeId") Long collegeId,
        @Param("roles") Collection<User.Role> roles,
        @Param("status") User.AccountStatus status,
        @Param("departmentId") Long departmentId,
        @Param("q") String q,
        Pageable pageable
    );

    @Query("""
        SELECT u FROM User u
        WHERE u.accountStatus = :status
          AND u.role IN :roles
          AND COALESCE(u.reviewedAt, u.updatedAt) < :cutoff
        ORDER BY u.id ASC
        """)
    List<User> findExpiredRejectedRegistrations(
        @Param("status") User.AccountStatus status,
        @Param("roles") Collection<User.Role> roles,
        @Param("cutoff") Instant cutoff
    );
}
