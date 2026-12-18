package com.example.labequipmentborrowingsystem.system.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_system_config", uniqueConstraints = @UniqueConstraint(name = "uk_config_key", columnNames = "config_key"))
@Getter
@Setter
public class SystemConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_key", nullable = false, length = 64)
    private String configKey;

    @Column(name = "config_value", nullable = false, length = 500)
    private String configValue;

    @Column(length = 255)
    private String description;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;

    @Column(name = "update_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP on update current_timestamp")
    private LocalDateTime updateTime;
}