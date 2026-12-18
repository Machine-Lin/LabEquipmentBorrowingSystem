package com.example.labequipmentborrowingsystem.equipment.repository;

import com.example.labequipmentborrowingsystem.equipment.entity.EquipmentCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EquipmentCategoryRepository extends JpaRepository<EquipmentCategory, Long> {

    List<EquipmentCategory> findAllByOrderBySortNoAsc();

    boolean existsByParentId(Long parentId);
}