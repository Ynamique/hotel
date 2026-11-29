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
 * 房间预定：客人通过美团/携程等渠道提前订房，房间 FREE -> RESERVED。
 * 到店后再在「入住办理」里把预定房间转为在住（RESERVED -> OCCUPIED）。
 */
public class BookingService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public Map<String, Object> createBooking(int roomId, String name, String idCard, String phone,
                                             String gender, String channel, LocalDateTime checkInDate,
                                             LocalDateTime expectedOut) throws Exception {
        Connection c = DB.conn();
        try {
            c.setAutoCommit(false);

            // 1. 行锁读房间，锁住后再校验
            Room r = lockRoom(c, roomId);
            if (r == null) {
                throw new BizException("房间不存在");
            }
            if (!"FREE".equals(r.status)) {
                throw new BizException("该房间当前不可预订（占用状态：" + r.status + "）");
            }
            if (!"CLEAN".equals(r.cleanStatus)) {
                throw new BizException("房间尚未清洁，无法预订");
            }
            if (r.maintenance == 1) {
                throw new BizException("房间维修中，无法预订");
            }

            // 2. 客户：按身份证查，存在则复用，不存在则新增
            int guestId = findOrCreateGuest(c, name, idCard, phone, gender);

            // 3. 房间置为已预订
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE room SET status='RESERVED', version=version+1 WHERE id=?")) {
                ps.setInt(1, roomId);
                ps.executeUpdate();
            }

            // 4. 写预定单
            String no = "BK" + LocalDateTime.now().format(NO_FMT);
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO booking(booking_no, guest_id, room_id, channel, check_in_date, expected_check_out) " +
                    "VALUES(?,?,?,?,?,?)")) {
                ps.setString(1, no);
                ps.setInt(2, guestId);
                ps.setInt(3, roomId);
                ps.setString(4, channel);
                ps.setTimestamp(5, Timestamp.valueOf(checkInDate));
                ps.setTimestamp(6, Timestamp.valueOf(expectedOut));
                ps.executeUpdate();
            }

            c.commit();

            Map<String, Object> res = new HashMap<>();
            res.put("bookingNo", no);
            res.put("roomNo", r.roomNo);
            res.put("guest", name);
            res.put("channel", channel);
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
