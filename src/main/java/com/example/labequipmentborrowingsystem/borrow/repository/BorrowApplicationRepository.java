package com.example.labequipmentborrowingsystem.borrow.repository;

import com.example.labequipmentborrowingsystem.borrow.entity.BorrowApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface BorrowApplicationRepository extends JpaRepository<BorrowApplication, Long>, JpaSpecificationExecutor<BorrowApplication> {

    List<BorrowApplication> findByStatus(String status);

    long countByApplicationNoStartingWith(String applicationNo);

    long countByStatus(String status);
}