package com.example.labequipmentborrowingsystem.borrow.repository;

import com.example.labequipmentborrowingsystem.borrow.entity.ReturnRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ReturnRecordRepository extends JpaRepository<ReturnRecord, Long> {

    Optional<ReturnRecord> findByBorrowRecordId(Long borrowRecordId);

    long countByReturnTimeBetween(LocalDateTime start, LocalDateTime end);
}