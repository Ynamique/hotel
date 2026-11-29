package com.hotel.service;

import com.hotel.db.DB;
import com.hotel.model.Room;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 房态查询 / 保洁 */
public class RoomService {

    // DateTimeFormatter 线程安全，可作静态字段（勿用 SimpleDateFormat）
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 一次查出全部房间 + 在住信息 + 预定信息，前端在内存里分组渲染房态图 */
    public List<Room> listAll() throws Exception {
        String sql =
                "SELECT r.id, r.room_no, r.type_id, r.floor, r.status, r.clean_status, r.maintenance, r.dnd, " +
                "       t.type_name, t.bed_type, t.base_price, " +
                "       ci.id AS checkin_id, g.name AS guest_name, ci.expected_check_out, " +
                "       bk.id AS booking_id, bk.channel AS book_channel, gb.name AS book_guest, " +
                "       gb.id_card AS book_id_card, gb.phone AS book_phone, bk.check_in_date AS book_check_in_date, " +
                "       bk.expected_check_out AS book_expected_check_out " +
                "FROM room r " +
                "JOIN room_type t ON r.type_id = t.id " +
                "LEFT JOIN check_in ci ON ci.room_id = r.id AND ci.status = 'IN_HOUSE' " +
                "LEFT JOIN guest g ON g.id = ci.guest_id " +
                "LEFT JOIN booking bk ON bk.room_id = r.id AND bk.status = 'RESERVED' " +
                "LEFT JOIN guest gb ON gb.id = bk.guest_id " +
                "ORDER BY r.floor, r.room_no";

        List<Room> list = new ArrayList<>();
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Room r = new Room();
                r.id = rs.getInt("id");
                r.roomNo = rs.getString("room_no");
                r.typeId = rs.getInt("type_id");
                r.floor = rs.getInt("floor");
                r.status = rs.getString("status");
                r.cleanStatus = rs.getString("clean_status");
                r.maintenance = rs.getInt("maintenance");
                r.dnd = rs.getInt("dnd");
                r.typeName = rs.getString("type_name");
                r.bedType = rs.getString("bed_type");
                r.basePrice = rs.getBigDecimal("base_price");

                int cid = rs.getInt("checkin_id");
                r.checkinId = rs.wasNull() ? null : cid;
                r.guestName = rs.getString("guest_name");
                Timestamp ts = rs.getTimestamp("expected_check_out");
                r.expectedCheckOut = ts == null ? null : ts.toLocalDateTime().format(FMT);

                int bid = rs.getInt("booking_id");
                r.bookingId = rs.wasNull() ? null : bid;
                r.bookChannel = rs.getString("book_channel");
                r.bookGuestName = rs.getString("book_guest");
                r.bookIdCard = rs.getString("book_id_card");
                r.bookPhone = rs.getString("book_phone");
                Timestamp bt = rs.getTimestamp("book_check_in_date");
                r.bookCheckInDate = bt == null ? null : bt.toLocalDateTime().format(FMT);
                Timestamp bo = rs.getTimestamp("book_expected_check_out");
                r.bookExpectedCheckOut = bo == null ? null : bo.toLocalDateTime().format(FMT);
                list.add(r);
            }
        }
        return list;
    }

    /** 保洁完成：DIRTY / CLEANING -> CLEAN */
    public void markClean(int roomId) throws Exception {
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE room SET clean_status='CLEAN' WHERE id=? AND clean_status IN ('DIRTY','CLEANING')")) {
            ps.setInt(1, roomId);
            ps.executeUpdate();
        }
    }

    /** 免打扰开关：0 关 / 1 开 */
    public void setDnd(int roomId, int dnd) throws Exception {
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE room SET dnd=? WHERE id=?")) {
            ps.setInt(1, dnd == 1 ? 1 : 0);
            ps.setInt(2, roomId);
            ps.executeUpdate();
        }
    }

    /** 住客自己的房间信息（用于住客端页面） */
    public Map<String, Object> myRoom(int checkinId) throws Exception {
        String sql = "SELECT r.room_no, r.status, r.clean_status, r.dnd, t.type_name, t.base_price, " +
                "g.name, ci.check_in_time, ci.expected_check_out " +
                "FROM check_in ci " +
                "JOIN room r ON r.id = ci.room_id " +
                "JOIN room_type t ON t.id = r.type_id " +
                "JOIN guest g ON g.id = ci.guest_id " +
                "WHERE ci.id=? AND ci.status='IN_HOUSE'";
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, checkinId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new BizException("入住信息不存在或已退房");
                }
                Map<String, Object> m = new HashMap<>();
                m.put("roomNo", rs.getString("room_no"));
                m.put("status", rs.getString("status"));
                m.put("cleanStatus", rs.getString("clean_status"));
                m.put("dnd", rs.getInt("dnd"));
                m.put("typeName", rs.getString("type_name"));
                m.put("basePrice", rs.getBigDecimal("base_price"));
                m.put("guestName", rs.getString("name"));
                Timestamp in = rs.getTimestamp("check_in_time");
                Timestamp out = rs.getTimestamp("expected_check_out");
                m.put("checkInTime", in == null ? null : in.toLocalDateTime().format(FMT));
                m.put("expectedCheckOut", out == null ? null : out.toLocalDateTime().format(FMT));
                return m;
            }
        }
    }
}
