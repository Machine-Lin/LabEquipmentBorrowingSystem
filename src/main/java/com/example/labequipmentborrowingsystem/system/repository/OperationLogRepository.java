package com.example.labequipmentborrowingsystem.system.repository;

import com.example.labequipmentborrowingsystem.system.entity.OperationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface OperationLogRepository extends JpaRepository<OperationLog, Long>, JpaSpecificationExecutor<OperationLog> {

    List<OperationLog> findTop5ByOrderByCreateTimeDesc();
}