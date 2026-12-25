package com.example.labequipmentborrowingsystem.borrow.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_borrow_application", uniqueConstraints = @UniqueConstraint(name = "uk_application_no", columnNames = "application_no"))
@Getter
@Setter
public class BorrowApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_no", nullable = false, length = 32)
    private String applicationNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "equipment_id", nullable = false)
    private Long equipmentId;

    @Column(name = "borrow_quantity", nullable = false, columnDefinition = "INT default 1")
    private Integer borrowQuantity;

    @Column(name = "expect_start_time", nullable = false)
    private LocalDateTime expectStartTime;

    @Column(name = "expect_end_time", nullable = false)
    private LocalDateTime expectEndTime;

    @Column(nullable = false, length = 500)
    private String purpose;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "is_urgent", nullable = false, columnDefinition = "TINYINT default 0")
    private Integer isUrgent = 0;

    @Column(nullable = false, length = 32, columnDefinition = "VARCHAR(32) default 'DRAFT'")
    private String status;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "approve_time")
    private LocalDateTime approveTime;

    @Column(name = "approve_remark", length = 500)
    private String approveRemark;

    @Column(name = "approve_source", nullable = false, length = 16, columnDefinition = "VARCHAR(16) default 'MANUAL'")
    private String approveSource = "MANUAL";

    @Column(name = "certify_time")
    private LocalDateTime certifyTime;

    @Column(name = "certify_remark", length = 500)
    private String certifyRemark;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "auto_evaluate_time")
    private LocalDateTime autoEvaluateTime;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;

    @Column(name = "update_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP on update current_timestamp")
    private LocalDateTime updateTime;
}