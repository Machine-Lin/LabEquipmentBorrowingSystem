package com.example.labequipmentborrowingsystem.equipment.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_repair_record")
@Getter
@Setter
public class RepairRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "equipment_id", nullable = false)
    private Long equipmentId;

    @Column(name = "borrow_record_id")
    private Long borrowRecordId;

    @Column(name = "report_user_id", nullable = false)
    private Long reportUserId;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(nullable = false, length = 32, columnDefinition = "VARCHAR(32) default 'REPAIRING'")
    private String status;

    @Column(name = "repair_time")
    private LocalDateTime repairTime;

    @Column(name = "repair_result", length = 500)
    private String repairResult;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;

    @Column(name = "update_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP on update current_timestamp")
    private LocalDateTime updateTime;
}