package com.example.labequipmentborrowingsystem.equipment.repository;

import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface EquipmentRepository extends JpaRepository<Equipment, Long>, JpaSpecificationExecutor<Equipment> {

    boolean existsByEquipmentNo(String equipmentNo);

    List<Equipment> findByDeleted(Integer deleted);

    long countByDeleted(Integer deleted);

    long countByDeletedAndStatus(Integer deleted, String status);

    long countByCategoryId(Long categoryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Equipment e where e.id = :id")
    Optional<Equipment> findWithLockById(@Param("id") Long id);
}