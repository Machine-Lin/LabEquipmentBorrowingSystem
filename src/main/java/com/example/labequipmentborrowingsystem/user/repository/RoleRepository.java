package com.example.labequipmentborrowingsystem.user.repository;

import com.example.labequipmentborrowingsystem.user.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    boolean existsByRoleCode(String roleCode);

    Optional<Role> findByRoleCode(String roleCode);

    long countByRoleCode(String roleCode);
}