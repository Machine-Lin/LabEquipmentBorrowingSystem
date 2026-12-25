package com.example.labequipmentborrowingsystem.borrow.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_return_record")
@Getter
@Setter
public class ReturnRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "borrow_record_id", nullable = false)
    private Long borrowRecordId;

    @Column(name = "return_user_id", nullable = false)
    private Long returnUserId;

    @Column(name = "return_time", nullable = false)
    private LocalDateTime returnTime;

    @Column(name = "return_condition", length = 32)
    private String returnCondition;

    @Column(name = "return_condition_desc", length = 500)
    private String returnConditionDesc;

    @Column(name = "verify_user_id")
    private Long verifyUserId;

    @Column(name = "verify_result", length = 32)
    private String verifyResult;

    @Column(name = "verify_time")
    private LocalDateTime verifyTime;

    @Column(name = "exception_desc", length = 500)
    private String exceptionDesc;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;
}