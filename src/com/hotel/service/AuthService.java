package com.hotel.service;

import com.hotel.db.DB;
import com.hotel.util.HashUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录与会话管理（靠登录账号分层）：
 *  - 管理员：用户名/密码（sys_user），登录后进管理端
 *  - 住客：用户名=房间号，密码=手机号（前台办完入住自动获得，退房后自动失效）
 */
public class AuthService {

    /** 登录会话（内存态，重启失效） */
    public static class Session {
        public String role;      // ADMIN / GUEST
        public int userId;       // 管理员 id
        public int checkinId;    // 住客入住单 id
        public int roomId;       // 住客房间 id
        public String roomNo;
        public String guestName;
        public String realName;
    }

    private static final Map<String, Session> SESSIONS = new ConcurrentHashMap<>();

    /** 登录，成功返回 {token, role, name, roomNo?} */
    public Map<String, Object> login(String username, String password) throws Exception {
        // 1. 管理员
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT id, password_hash, real_name, role FROM sys_user WHERE username=?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && HashUtil.sha256(password).equals(rs.getString("password_hash"))) {
                    Session s = new Session();
                    s.role = "ADMIN";
                    s.userId = rs.getInt("id");
                    s.realName = rs.getString("real_name");
                    String token = put(s);
                    Map<String, Object> res = new HashMap<>();
                    res.put("token", token);
                    res.put("role", "ADMIN");
                    res.put("name", s.realName);
                    return res;
                }
            }
        }

        // 2. 住客：房间号 + 手机号（在住中）
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT ci.id, ci.room_id, r.room_no, g.name " +
                     "FROM check_in ci JOIN room r ON r.id = ci.room_id JOIN guest g ON g.id = ci.guest_id " +
                     "WHERE r.room_no=? AND ci.status='IN_HOUSE' AND g.phone=?")) {
            ps.setString(1, username);
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Session s = new Session();
                    s.role = "GUEST";
                    s.checkinId = rs.getInt("id");
                    s.roomId = rs.getInt("room_id");
                    s.roomNo = rs.getString("room_no");
                    s.guestName = rs.getString("name");
                    String token = put(s);
                    Map<String, Object> res = new HashMap<>();
                    res.put("token", token);
                    res.put("role", "GUEST");
                    res.put("name", s.guestName);
                    res.put("roomNo", s.roomNo);
                    return res;
                }
            }
        }

        throw new BizException("用户名或密码错误");
    }

    public Session session(String token) {
        return token == null ? null : SESSIONS.get(token);
    }

    public void logout(String token) {
        if (token != null) {
            SESSIONS.remove(token);
        }
    }

    private String put(Session s) {
        String token = UUID.randomUUID().toString().replace("-", "");
        SESSIONS.put(token, s);
        return token;
    }
}
