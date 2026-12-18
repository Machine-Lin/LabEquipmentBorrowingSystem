package com.example.labequipmentborrowingsystem.overdue.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_overdue_reminder")
@Getter
@Setter
public class OverdueReminder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "borrow_record_id", nullable = false)
    private Long borrowRecordId;

    @Column(name = "remind_type", nullable = false, length = 32)
    private String remindType;

    @Column(name = "remind_user_id")
    private Long remindUserId;

    @Column(name = "remind_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime remindTime;

    @Column(length = 255)
    private String result;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;
}