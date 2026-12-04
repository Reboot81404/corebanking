package com.bank.corebanking_prod.feature.ledger.repository;

import com.bank.corebanking_prod.feature.ledger.model.entity.JournalEntryLineEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

@Repository
public interface JournalEntryLineRepository extends JpaRepository<JournalEntryLineEntity, Long> {

    interface LedgerBalanceProjection {
        Long getLedgerAccountId();
        BigDecimal getTotalDebit();
        BigDecimal getTotalCredit();
    }

    @Query("SELECT l.ledgerAccount.id AS ledgerAccountId, " +
           "COALESCE(SUM(l.debitAmount), 0.00) AS totalDebit, " +
           "COALESCE(SUM(l.creditAmount), 0.00) AS totalCredit " +
           "FROM JournalEntryLineEntity l " +
           "WHERE l.ledgerAccount.id IN :accountIds " +
           "GROUP BY l.ledgerAccount.id")
    List<LedgerBalanceProjection> sumTotalsByLedgerAccountIds(@Param("accountIds") Collection<Long> accountIds);

    @Query("SELECT l.journalEntry.id FROM JournalEntryLineEntity l " +
           "WHERE l.journalEntry.status = com.bank.corebanking_prod.feature.ledger.model.enums.JournalEntryStatus.POSTED " +
           "GROUP BY l.journalEntry.id " +
           "HAVING COALESCE(SUM(l.debitAmount), 0.00) <> COALESCE(SUM(l.creditAmount), 0.00)")
    Page<Long> findUnbalancedPostedJournalEntryIds(Pageable pageable);

    @Query("SELECT COALESCE(SUM(l.debitAmount), 0.00) FROM JournalEntryLineEntity l WHERE l.ledgerAccount.id = :accountId")
    BigDecimal sumDebitByLedgerAccountId(@Param("accountId") Long accountId);

    @Query("SELECT COALESCE(SUM(l.creditAmount), 0.00) FROM JournalEntryLineEntity l WHERE l.ledgerAccount.id = :accountId")
    BigDecimal sumCreditByLedgerAccountId(@Param("accountId") Long accountId);

    List<JournalEntryLineEntity> findByJournalEntryId(Long journalEntryId);
}
