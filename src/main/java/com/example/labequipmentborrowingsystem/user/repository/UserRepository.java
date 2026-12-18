package com.example.labequipmentborrowingsystem.user.repository;

import com.example.labequipmentborrowingsystem.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByLoginNo(String loginNo);

    long countByRoles_Id(Long roleId);

    List<User> findByDeletedAndRoles_RoleCode(Integer deleted, String roleCode);
}