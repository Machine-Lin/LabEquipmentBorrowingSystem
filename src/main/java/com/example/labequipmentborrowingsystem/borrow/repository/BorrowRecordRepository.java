package com.example.labequipmentborrowingsystem.borrow.repository;

import com.example.labequipmentborrowingsystem.borrow.entity.BorrowRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface BorrowRecordRepository extends JpaRepository<BorrowRecord, Long>, JpaSpecificationExecutor<BorrowRecord> {

    List<BorrowRecord> findByStatusAndIsOverdue(String status, Integer isOverdue);

    List<BorrowRecord> findByEquipmentIdAndStatusIn(Long equipmentId, Collection<String> statuses);

    java.util.Optional<BorrowRecord> findByApplicationId(Long applicationId);

    java.util.Optional<BorrowRecord> findByIdAndUserId(Long id, Long userId);

    List<BorrowRecord> findByStatus(String status);

    List<BorrowRecord> findByEquipmentIdAndStatus(Long equipmentId, String status);

    List<BorrowRecord> findByUserIdAndStatusIn(Long userId, Collection<String> statuses);

    List<BorrowRecord> findByStatusIn(Collection<String> statuses);

    List<BorrowRecord> findByBorrowedTimeBetween(LocalDateTime start, LocalDateTime end);

    List<BorrowRecord> findByUserIdOrderByBorrowedTimeAsc(Long userId);

    List<BorrowRecord> findByEquipmentIdAndBorrowedTimeBetween(Long equipmentId, LocalDateTime start, LocalDateTime end);

    long countByStatus(String status);

    long countByStatusAndIsOverdue(String status, Integer isOverdue);

    long countByUserId(Long userId);

    long countByUserIdAndIsOverdue(Long userId, Integer isOverdue);

    @Query("select r from BorrowRecord r where r.borrowedTime <= :end and (r.actualReturnTime is null or r.actualReturnTime >= :start)")
    List<BorrowRecord> findOverlappingRange(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}