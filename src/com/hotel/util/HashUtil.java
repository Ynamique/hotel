package com.hotel.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** SHA-256 加盐哈希，用于管理员密码。 */
public final class HashUtil {

    private static final String SALT = "hotel_ms_salt";

    private HashUtil() {
    }

    public static String sha256(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((SALT + raw).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("密码哈希失败", e);
        }
    }
}
