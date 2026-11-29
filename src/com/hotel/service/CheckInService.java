package com.hotel.service;

import com.hotel.db.DB;
import com.hotel.model.Room;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * 入住登记：事务 + 行锁（SELECT ... FOR UPDATE），防止两人同时抢同一间房。
 */
public class CheckInService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public Map<String, Object> checkIn(int roomId, String name, String idCard, String phone,
                                       String gender, LocalDateTime expectedOut) throws Exception {
        Connection c = DB.conn();
        try {
            c.setAutoCommit(false);

            // 1. 行锁读房间，锁住后再校验，避免并发超卖
            Room r = lockRoom(c, roomId);
            if (r == null) {
                throw new BizException("房间不存在");
            }
            boolean fromReserved = "RESERVED".equals(r.status);
            if (!"FREE".equals(r.status) && !fromReserved) {
                throw new BizException("该房间当前不可入住（占用状态：" + r.status + "）");
            }
            if (!"CLEAN".equals(r.cleanStatus)) {
                throw new BizException("房间尚未清洁，无法入住");
            }
            if (r.maintenance == 1) {
                throw new BizException("房间维修中，无法入住");
            }

            // 2. 客户：按身份证查，存在则复用，不存在则新增
            int guestId = findOrCreateGuest(c, name, idCard, phone, gender);

            // 3. 房间置为在住
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE room SET status='OCCUPIED', version=version+1 WHERE id=?")) {
                ps.setInt(1, roomId);
                ps.executeUpdate();
            }

            // 3.1 预定转入住：预定单标记为已入住
            if (fromReserved) {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE booking SET status='CHECKED_IN' WHERE room_id=? AND status='RESERVED'")) {
                    ps.setInt(1, roomId);
                    ps.executeUpdate();
                }
            }

            // 4. 写入住单
            String no = "CI" + LocalDateTime.now().format(NO_FMT);
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO check_in(checkin_no, guest_id, room_id, check_in_time, expected_check_out) " +
                    "VALUES(?,?,?,NOW(),?)")) {
                ps.setString(1, no);
                ps.setInt(2, guestId);
                ps.setInt(3, roomId);
                ps.setTimestamp(4, Timestamp.valueOf(expectedOut));
                ps.executeUpdate();
            }

            c.commit();

            Map<String, Object> res = new HashMap<>();
            res.put("checkinNo", no);
            res.put("roomNo", r.roomNo);
            res.put("guest", name);
            return res;
        } catch (Exception e) {
            c.rollback();
            throw e;
        } finally {
            try {
                c.setAutoCommit(true);
            } catch (Exception ignored) {
            }
            c.close();
        }
    }

    private Room lockRoom(Connection c, int roomId) throws Exception {
        String sql = "SELECT id, room_no, status, clean_status, maintenance FROM room WHERE id=? FOR UPDATE";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, roomId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Room r = new Room();
                r.id = rs.getInt("id");
                r.roomNo = rs.getString("room_no");
                r.status = rs.getString("status");
                r.cleanStatus = rs.getString("clean_status");
                r.maintenance = rs.getInt("maintenance");
                return r;
            }
        }
    }

    private int findOrCreateGuest(Connection c, String name, String idCard, String phone,
                                  String gender) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("SELECT id FROM guest WHERE id_card=?")) {
            ps.setString(1, idCard);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO guest(name, id_card, phone, gender) VALUES(?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, idCard);
            ps.setString(3, phone);
            ps.setString(4, "M".equalsIgnoreCase(gender) ? "M" : "F");
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new BizException("客户信息保存失败");
    }
}
