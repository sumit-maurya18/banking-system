package com.banking.bankingSystem.repository;

import com.banking.bankingSystem.entity.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IdempotencyRecordRepository
        extends JpaRepository<IdempotencyRecord, String> {

    @Query("""
            SELECT record
            FROM IdempotencyRecord record
            JOIN FETCH record.transaction
            WHERE record.idempotencyKey = :idempotencyKey
            """)
    Optional<IdempotencyRecord> findWithTransactionByIdempotencyKey(
            @Param("idempotencyKey") String idempotencyKey
    );
}