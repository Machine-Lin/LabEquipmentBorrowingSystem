package com.example.labequipmentborrowingsystem.credit.repository;

import com.example.labequipmentborrowingsystem.credit.entity.CreditDeduction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CreditDeductionRepository extends JpaRepository<CreditDeduction, Long> {

    List<CreditDeduction> findByUserId(Long userId);

    List<CreditDeduction> findByUserIdAndDeductionType(Long userId, String deductionType);

    List<CreditDeduction> findByBorrowRecordId(Long borrowRecordId);

    boolean existsByBorrowRecordIdAndDeductionType(Long borrowRecordId, String deductionType);
}