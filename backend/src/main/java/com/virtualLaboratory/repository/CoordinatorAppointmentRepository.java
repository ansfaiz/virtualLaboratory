package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.CoordinatorAppointment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CoordinatorAppointmentRepository extends JpaRepository<CoordinatorAppointment, Long> {

    @Query("""
        SELECT c.batch.id FROM CoordinatorAppointment c
        WHERE c.teacher.id = :teacherId
          AND c.college.id = :collegeId
          AND c.active = true
        ORDER BY c.batch.id ASC
        """)
    List<Long> findActiveBatchIdsByTeacherIdAndCollegeId(
        @Param("teacherId") Long teacherId,
        @Param("collegeId") Long collegeId
    );

    @Query("""
        SELECT c.teacher.id, c.batch.id FROM CoordinatorAppointment c
        WHERE c.college.id = :collegeId
          AND c.teacher.id IN :teacherIds
          AND c.active = true
        ORDER BY c.batch.id ASC
        """)
    List<Object[]> findActiveBatchIdsByTeacherIdsAndCollegeId(
        @Param("collegeId") Long collegeId,
        @Param("teacherIds") Collection<Long> teacherIds
    );

    @Query("""
        SELECT c FROM CoordinatorAppointment c
        JOIN FETCH c.batch b
        JOIN FETCH c.teacher t
        JOIN FETCH t.user u
        JOIN FETCH t.department d
        LEFT JOIN FETCH c.appointedBy
        LEFT JOIN FETCH c.revokedBy
        WHERE c.college.id = :collegeId
        ORDER BY c.active DESC, c.appointedAt DESC, c.id DESC
        """)
    List<CoordinatorAppointment> findByCollegeIdWithDetails(@Param("collegeId") Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CoordinatorAppointment c WHERE c.id = :id AND c.college.id = :collegeId")
    Optional<CoordinatorAppointment> findLockedByIdAndCollegeId(@Param("id") Long id, @Param("collegeId") Long collegeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c FROM CoordinatorAppointment c
        WHERE c.batch.id = :batchId
          AND c.college.id = :collegeId
          AND c.active = true
        """)
    Optional<CoordinatorAppointment> findActiveByBatchIdAndCollegeIdForUpdate(
        @Param("batchId") Long batchId,
        @Param("collegeId") Long collegeId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c FROM CoordinatorAppointment c
        WHERE c.teacher.id = :teacherId
          AND c.college.id = :collegeId
          AND c.active = true
        """)
    List<CoordinatorAppointment> findActiveByTeacherIdAndCollegeIdForUpdate(
        @Param("teacherId") Long teacherId,
        @Param("collegeId") Long collegeId
    );

    boolean existsByTeacherIdAndCollegeId(Long teacherId, Long collegeId);

    boolean existsByAppointedByIdOrRevokedById(Long appointedById, Long revokedById);

    long countByCollegeIdAndActiveTrue(Long collegeId);
}
