package com.example.labequipmentborrowingsystem.borrow.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "t_borrow_record", uniqueConstraints = @UniqueConstraint(name = "uk_record_application", columnNames = "application_id"))
@Getter
@Setter
public class BorrowRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "equipment_id", nullable = false)
    private Long equipmentId;

    @Column(name = "borrow_quantity", nullable = false, columnDefinition = "INT default 1")
    private Integer borrowQuantity;

    @Column(name = "borrowed_time", nullable = false)
    private LocalDateTime borrowedTime;

    @Column(name = "expect_return_time", nullable = false)
    private LocalDateTime expectReturnTime;

    @Column(name = "actual_return_time")
    private LocalDateTime actualReturnTime;

    @Column(nullable = false, length = 32, columnDefinition = "VARCHAR(32) default 'BORROWING'")
    private String status;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "is_overdue", nullable = false, columnDefinition = "TINYINT default 0")
    private Integer isOverdue;

    @Column(name = "last_remind_date")
    private LocalDate lastRemindDate;

    @Column(name = "verify_result", length = 32)
    private String verifyResult;

    @Column(name = "verify_user_id")
    private Long verifyUserId;

    @Column(name = "verify_time")
    private LocalDateTime verifyTime;

    @Column(name = "verify_remark", length = 500)
    private String verifyRemark;

    @Column(name = "verify_source", length = 32)
    private String verifySource;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;

    @Column(name = "update_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP on update current_timestamp")
    private LocalDateTime updateTime;
}