package com.banking.bankingSystem.repository.reporting;

import com.banking.bankingSystem.dto.reporting.*;
import com.banking.bankingSystem.entity.Transaction;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface TransactionReportingRepository
        extends JpaRepository<Transaction, Long> {

    /*
     * REPORT 1:
     * Top 10 accounts by transaction volume.
     *
     * UNION removes duplicate account-transaction pairs.
     * This prevents a same-account transaction from being
     * counted twice for that account.
     */
    @Query(value = """
            WITH account_transactions AS (
                SELECT
                    source_account_id AS account_id,
                    id AS transaction_pk,
                    amount
                FROM transactions
                WHERE source_account_id IS NOT NULL

                UNION

                SELECT
                    destination_account_id AS account_id,
                    id AS transaction_pk,
                    amount
                FROM transactions
                WHERE destination_account_id IS NOT NULL
            )
            SELECT
                a.account_id AS "accountId",
                a.account_number AS "accountNumber",
                c.full_name AS "customerName",
                COUNT(*) AS "transactionCount",
                COALESCE(SUM(at.amount), 0) AS "totalAmount"
            FROM account_transactions at
            JOIN accounts a
                ON a.account_id = at.account_id
            JOIN customers c
                ON c.customer_id = a.customer_id
            GROUP BY
                a.account_id,
                a.account_number,
                c.full_name
            ORDER BY
                COUNT(*) DESC,
                SUM(at.amount) DESC
            LIMIT 10
            """, nativeQuery = true)
    List<TopAccountReport> findTop10AccountsByTransactionVolume();


    /*
     * REPORT 2:
     * Failed transactions grouped by category, reason and stage.
     */
    @Query(value = """
            SELECT
                ft.error_category AS "errorCategory",
                ft.failure_reason AS "failureReason",
                ft.failure_stage AS "failureStage",
                COUNT(*) AS "failureCount"
            FROM failed_transactions ft
            GROUP BY
                ft.error_category,
                ft.failure_reason,
                ft.failure_stage
            ORDER BY
                COUNT(*) DESC,
                ft.error_category ASC
            """, nativeQuery = true)
    List<FailedTransactionReport> findFailedTransactionsGroupedByReason();


    /*
     * REPORT 3:
     * Daily successful transaction amount grouped by type.
     */
    @Query(value = """
            SELECT
                CAST(t.created_at AS DATE) AS "transactionDate",
                t.transaction_type AS "transactionType",
                COUNT(*) AS "transactionCount",
                COALESCE(SUM(t.amount), 0) AS "totalAmount"
            FROM transactions t
            WHERE t.status = 'SUCCESS'
              AND t.created_at >= :from
              AND t.created_at < :to
            GROUP BY
                CAST(t.created_at AS DATE),
                t.transaction_type
            ORDER BY
                CAST(t.created_at AS DATE) DESC,
                t.transaction_type ASC
            """, nativeQuery = true)
    List<DailyTransactionVolumeReport> findDailyTransactionVolume(
            @Param("from") Instant from,
            @Param("to") Instant to
    );


    /*
     * REPORT 4:
     * Accounts having more than the supplied transaction threshold.
     */
    @Query(value = """
            WITH account_transactions AS (
                SELECT
                    source_account_id AS account_id,
                    id AS transaction_pk
                FROM transactions
                WHERE source_account_id IS NOT NULL

                UNION

                SELECT
                    destination_account_id AS account_id,
                    id AS transaction_pk
                FROM transactions
                WHERE destination_account_id IS NOT NULL
            )
            SELECT
                a.account_id AS "accountId",
                a.account_number AS "accountNumber",
                c.full_name AS "customerName",
                COUNT(*) AS "transactionCount"
            FROM account_transactions at
            JOIN accounts a
                ON a.account_id = at.account_id
            JOIN customers c
                ON c.customer_id = a.customer_id
            GROUP BY
                a.account_id,
                a.account_number,
                c.full_name
            HAVING COUNT(*) > :threshold
            ORDER BY
                COUNT(*) DESC
            """, nativeQuery = true)
    List<HighActivityAccountReport> findAccountsAboveTransactionThreshold(
            @Param("threshold") long threshold
    );


    /*
     * REPORT 5:
     * Complete transaction history for all accounts belonging
     * to the selected customer.
     */
    @Query(value = """
            SELECT
                t.transaction_id AS "transactionId",
                t.transaction_type AS "transactionType",
                t.amount AS "amount",
                t.status AS "status",
                t.created_at AS "createdAt",
                t.completed_at AS "completedAt",
                source.account_number AS "sourceAccountNumber",
                destination.account_number AS "destinationAccountNumber"
            FROM transactions t
            LEFT JOIN accounts source
                ON source.account_id = t.source_account_id
            LEFT JOIN accounts destination
                ON destination.account_id = t.destination_account_id
            WHERE EXISTS (
                SELECT 1
                FROM accounts customer_account
                WHERE customer_account.customer_id = :customerId
                  AND (
                      customer_account.account_id = t.source_account_id
                      OR customer_account.account_id = t.destination_account_id
                  )
            )
            ORDER BY t.created_at DESC
            """, nativeQuery = true)
    List<CustomerTransactionHistoryReport> findCustomerTransactionHistory(
            @Param("customerId") Long customerId,
            Pageable pageable
    );
}