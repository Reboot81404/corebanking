package com.bank.corebanking_prod.feature.payment.repository;

import com.bank.corebanking_prod.feature.payment.model.entity.TransactionHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TransactionHistoryRepository extends JpaRepository<TransactionHistoryEntity, Long> {

    // Read/select with using sender or receiver
    List<TransactionHistoryEntity> findBySenderIbanOrReceiverIban(String senderIban, String receiverIban);

    @Query("SELECT t FROM TransactionHistoryEntity t " +
           "WHERE (t.senderIban = :iban OR t.receiverIban = :iban) " +
           "AND (:from IS NULL OR t.timestamp >= :from) " +
           "AND (:to IS NULL OR t.timestamp < :to) " +
           "ORDER BY t.timestamp DESC, t.id DESC")
    Page<TransactionHistoryEntity> findAccountTransactions(
            @Param("iban") String iban,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    @Query("SELECT t FROM TransactionHistoryEntity t " +
           "WHERE t.senderIban = :iban " +
           "AND (:from IS NULL OR t.timestamp >= :from) " +
           "AND (:to IS NULL OR t.timestamp < :to) " +
           "ORDER BY t.timestamp DESC, t.id DESC")
    Page<TransactionHistoryEntity> findAccountDebits(
            @Param("iban") String iban,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    @Query("SELECT t FROM TransactionHistoryEntity t " +
           "WHERE t.receiverIban = :iban " +
           "AND (:from IS NULL OR t.timestamp >= :from) " +
           "AND (:to IS NULL OR t.timestamp < :to) " +
           "ORDER BY t.timestamp DESC, t.id DESC")
    Page<TransactionHistoryEntity> findAccountCredits(
            @Param("iban") String iban,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);
}
