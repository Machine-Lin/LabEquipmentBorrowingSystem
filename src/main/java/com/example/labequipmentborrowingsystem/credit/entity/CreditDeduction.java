package com.example.labequipmentborrowingsystem.credit.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信用分扣分记录。
 * 用于记录失信（归还声明与验核不符）、设备损坏、设备丢失等行为的扣分事件，
 * 与逾期扣分共同构成用户当前信用分的扣减来源。
 * deductionType 区分扣分类型：MISMATCH 失信声明不符 / DAMAGE 设备损坏 / LOST 设备丢失。
 */
@Entity
@Table(name = "t_credit_deduction")
@Getter
@Setter
public class CreditDeduction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "borrow_record_id", nullable = false)
    private Long borrowRecordId;

    @Column(name = "deduction_type", nullable = false, length = 32)
    private String deductionType;

    @Column(name = "deduction_score", nullable = false)
    private Integer deductionScore;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;
}