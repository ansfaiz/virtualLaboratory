package com.virtualLaboratory.repository;

import com.virtualLaboratory.entities.EmailReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface EmailReservationRepository extends JpaRepository<EmailReservation, String> {

    Optional<EmailReservation> findByEmail(String email);

    Optional<EmailReservation> findByOwnerTypeAndOwnerId(EmailReservation.OwnerType ownerType, Long ownerId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE EmailReservation e
        SET e.ownerType = :newOwnerType,
            e.ownerId = :newOwnerId,
            e.status = :newStatus,
            e.expiresAt = :expiresAt,
            e.updatedAt = :now
        WHERE e.email = :email
          AND e.ownerType = :expectedOwnerType
          AND e.ownerId = :expectedOwnerId
        """)
    int transferOwnership(
        @Param("email") String email,
        @Param("expectedOwnerType") EmailReservation.OwnerType expectedOwnerType,
        @Param("expectedOwnerId") Long expectedOwnerId,
        @Param("newOwnerType") EmailReservation.OwnerType newOwnerType,
        @Param("newOwnerId") Long newOwnerId,
        @Param("newStatus") EmailReservation.Status newStatus,
        @Param("expiresAt") Instant expiresAt,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        DELETE FROM EmailReservation e
        WHERE e.email = :email
          AND e.ownerType = :expectedOwnerType
          AND e.ownerId = :expectedOwnerId
        """)
    int deleteOwnedReservation(
        @Param("email") String email,
        @Param("expectedOwnerType") EmailReservation.OwnerType expectedOwnerType,
        @Param("expectedOwnerId") Long expectedOwnerId
    );
}
