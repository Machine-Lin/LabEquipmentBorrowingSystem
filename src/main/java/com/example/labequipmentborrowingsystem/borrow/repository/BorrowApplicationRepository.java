package com.example.labequipmentborrowingsystem.borrow.repository;

import com.example.labequipmentborrowingsystem.borrow.entity.BorrowApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.List;

public interface BorrowApplicationRepository extends JpaRepository<BorrowApplication, Long>, JpaSpecificationExecutor<BorrowApplication> {

    List<BorrowApplication> findByStatus(String status);

    List<BorrowApplication> findByStatusAndExpectStartTimeLessThanEqual(String status, LocalDateTime time);

    long countByApplicationNoStartingWith(String applicationNo);

    long countByStatus(String status);
}