package com.example.labequipmentborrowingsystem.user.repository;

import com.example.labequipmentborrowingsystem.user.entity.Permission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PermissionRepository extends JpaRepository<Permission, Long> {

    List<Permission> findByPermCodeIn(Collection<String> permCodes);
}