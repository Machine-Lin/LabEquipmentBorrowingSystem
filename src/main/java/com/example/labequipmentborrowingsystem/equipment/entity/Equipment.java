package com.example.labequipmentborrowingsystem.equipment.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "t_equipment", uniqueConstraints = @UniqueConstraint(name = "uk_equipment_no", columnNames = "equipment_no"))
@Getter
@Setter
public class Equipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "equipment_no", nullable = false, length = 64)
    private String equipmentNo;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(length = 64)
    private String model;

    @Column(length = 64)
    private String brand;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "serial_no", length = 64)
    private String serialNo;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(precision = 12, scale = 2)
    private BigDecimal price;

    @Column(length = 128)
    private String location;

    @Column(name = "image_url", length = 255)
    private String imageUrl;

    @Column(nullable = false, length = 32, columnDefinition = "VARCHAR(32) default 'IN_STOCK'")
    private String status;

    @Column(name = "stock_quantity", nullable = false, columnDefinition = "INT default 1")
    private Integer stockQuantity;

    @Column(name = "qr_code", length = 128)
    private String qrCode;

    @Column(length = 500)
    private String remark;

    @Column(name = "create_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP")
    private LocalDateTime createTime;

    @Column(name = "update_time", nullable = false, updatable = false, insertable = false, columnDefinition = "DATETIME default CURRENT_TIMESTAMP on update current_timestamp")
    private LocalDateTime updateTime;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(nullable = false, columnDefinition = "TINYINT default 0")
    private Integer deleted;
}