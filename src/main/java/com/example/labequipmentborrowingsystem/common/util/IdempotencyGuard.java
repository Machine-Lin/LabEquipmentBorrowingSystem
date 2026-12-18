package com.example.labequipmentborrowingsystem.common.util;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 幂等守卫（骨架实现）。
 * 基于进程内 Map 的 SET 语义；生产环境可无缝替换为 Redis SETNX + 过期时间，
 * 对外 API（tryAcquire / release）保持不变。
 */
public class IdempotencyGuard {

    private static final Map<String, Object> KEYS = new ConcurrentHashMap<>();

    private IdempotencyGuard() {
    }

    public static boolean tryAcquire(String key) {
        return KEYS.putIfAbsent(Objects.requireNonNull(key), Boolean.TRUE) == null;
    }

    public static void release(String key) {
        if (key != null) {
            KEYS.remove(key);
        }
    }
}