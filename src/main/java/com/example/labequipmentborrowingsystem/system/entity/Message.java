package com.example.labequipmentborrowingsystem.system.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_message")
@Getter
@Setter
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "receiver_id", nullable = false)
    private Long receiverId;

    @Column(nullable = false, length = 128)
    private String title;

    @Column(length = 1000)
    private String content;

    @Column(name = "msg_type", nullable = false, length = 32)
    private String msgType;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "is_read", nullable = false, columnDefinition = "TINYINT default 0")
    private Integer isRead;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(nullable = false, columnDefinition = "TINYINT default 0")
    private Integer deleted;
}