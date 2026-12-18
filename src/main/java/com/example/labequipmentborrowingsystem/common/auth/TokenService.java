package com.example.labequipmentborrowingsystem.common.auth;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.Map;

/**
 * 令牌服务（骨架实现：内存存储）。
 * 生产环境可替换为 Redis + JWT（签发时仍只落 userId，权限实时从库读取），
 * 对外 API（issue/resolve/revoke）保持不变。
 */
@Component
public class TokenService {

    private static class Entry {
        final Long userId;
        final long expireAt;

        Entry(Long userId, long expireAt) {
            this.userId = userId;
            this.expireAt = expireAt;
        }
    }

    private static final long EXPIRE_MILLIS = TimeUnit.HOURS.toMillis(2);
    private final Map<String, Entry> tokens = new ConcurrentHashMap<>();

    public String issue(Long userId) {
        String token = UUID.randomUUID().toString().replace("-", "")
                + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(String.valueOf(userId).getBytes(StandardCharsets.UTF_8));
        tokens.put(token, new Entry(userId, System.currentTimeMillis() + EXPIRE_MILLIS));
        return token;
    }

    public Long resolve(String token) {
        Entry entry = tokens.get(token);
        if (entry == null) {
            return null;
        }
        if (entry.expireAt < System.currentTimeMillis()) {
            tokens.remove(token);
            return null;
        }
        return entry.userId;
    }

    public void revoke(String token) {
        if (token != null) {
            tokens.remove(token);
        }
    }
}