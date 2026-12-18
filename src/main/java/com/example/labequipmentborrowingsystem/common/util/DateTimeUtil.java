package com.example.labequipmentborrowingsystem.common.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 日期时间工具：统一 LocalDateTime/LocalDate 的解析与格式化，
 * 与接口文档 JSON 请求体中 "yyyy-MM-dd HH:mm:ss" / "yyyy-MM-dd" 格式保持一致。
 */
public final class DateTimeUtil {

    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private DateTimeUtil() {
    }

    public static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trim = value.trim();
        try {
            return LocalDateTime.parse(trim, DATE_TIME);
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(trim, DATE).atStartOfDay();
            } catch (DateTimeParseException e2) {
                return null;
            }
        }
    }

    public static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return LocalDate.parse(value.trim(), DATE);
    }

    public static String format(LocalDateTime value) {
        return value == null ? null : DATE_TIME.format(value);
    }

    public static String format(LocalDate value) {
        return value == null ? null : DATE.format(value);
    }
}