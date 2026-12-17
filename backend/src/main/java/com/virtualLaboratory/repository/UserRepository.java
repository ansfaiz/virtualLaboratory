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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.role = :role AND u.accountStatus = :accountStatus ORDER BY u.id ASC")
    List<User> findByRoleAndAccountStatusForUpdate(
        @Param("role") User.Role role,
        @Param("accountStatus") User.AccountStatus accountStatus
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE User u SET u.tokenVersion = u.tokenVersion + 1 WHERE u.college.id = :collegeId")
    int incrementTokenVersionByCollegeId(@Param("collegeId") Long collegeId);
}
