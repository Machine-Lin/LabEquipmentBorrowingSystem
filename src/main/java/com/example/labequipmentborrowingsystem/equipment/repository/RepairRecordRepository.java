package com.example.labequipmentborrowingsystem.equipment.repository;

import com.example.labequipmentborrowingsystem.equipment.entity.RepairRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface RepairRecordRepository extends JpaRepository<RepairRecord, Long>, JpaSpecificationExecutor<RepairRecord> {

    List<RepairRecord> findByEquipmentIdOrderByIdDesc(Long equipmentId);
}