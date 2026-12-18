package com.example.labequipmentborrowingsystem.user.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_permission", uniqueConstraints = @UniqueConstraint(name = "uk_perm_code", columnNames = "perm_code"))
@Getter
@Setter
public class Permission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "perm_code", nullable = false, length = 64)
    private String permCode;

    @Column(name = "perm_name", nullable = false, length = 64)
    private String permName;

    @Column(length = 255)
    private String description;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;
}