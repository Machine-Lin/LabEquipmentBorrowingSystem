package com.example.labequipmentborrowingsystem.common.util;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 请求参数取值工具：统一处理 Map body / query 中 Number、String、Boolean 的取值与默认值。
 */
public final class ValueUtils {

    private ValueUtils() {
    }

    public static String str(Map<String, Object> map, String key) {
        Object value = map == null ? null : map.get(key);
        return value == null ? null : value.toString();
    }

    public static String str(Map<String, Object> map, String key, String defaultValue) {
        String value = str(map, key);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    public static Integer intOf(Map<String, Object> map, String key, Integer defaultValue) {
        String value = str(map, key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static Long longOf(Map<String, Object> map, String key) {
        String value = str(map, key);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Boolean boolOf(Map<String, Object> map, String key, Boolean defaultValue) {
        String value = str(map, key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    public static BigDecimal decimalOf(Map<String, Object> map, String key) {
        String value = str(map, key);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}