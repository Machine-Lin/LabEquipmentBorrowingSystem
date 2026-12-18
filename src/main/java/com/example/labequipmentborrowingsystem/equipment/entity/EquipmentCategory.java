package com.example.labequipmentborrowingsystem.equipment.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_equipment_category")
@Getter
@Setter
public class EquipmentCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "parent_id", nullable = false, columnDefinition = "BIGINT default 0")
    private Long parentId;

    @Column(name = "category_name", nullable = false, length = 64)
    private String categoryName;

    @Column(name = "sort_no", nullable = false, columnDefinition = "INT default 0")
    private Integer sortNo;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;

    @Column(name = "update_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP on update current_timestamp")
    private LocalDateTime updateTime;
}