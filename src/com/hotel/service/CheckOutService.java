package com.hotel.service;

import com.hotel.db.DB;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * 退房结算：事务 + 行锁。
 * 退房会把房间变成“空闲 + 待清洁”（脏房），所以退房不要求清洁；入住才要求。
 * 晚数 = ceil(实际小时 / 24)，最少 1 晚。
 */
public class CheckOutService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public Map<String, Object> checkOut(int checkinId) throws Exception {
        Connection c = DB.conn();
        try {
            c.setAutoCommit(false);

            // 1. 行锁读入住单 + 房型单价
            String sql =
                    "SELECT ci.id, ci.room_id, ci.check_in_time, r.room_no, t.base_price " +
                    "FROM check_in ci " +
                    "JOIN room r ON r.id = ci.room_id " +
                    "JOIN room_type t ON t.id = r.type_id " +
                    "WHERE ci.id=? AND ci.status='IN_HOUSE' FOR UPDATE";

            int roomId;
            String roomNo;
            BigDecimal basePrice;
            LocalDateTime checkInTime;
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, checkinId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new BizException("入住单不存在或已退房");
                    }
                    roomId = rs.getInt("room_id");
                    roomNo = rs.getString("room_no");
                    basePrice = rs.getBigDecimal("base_price");
                    checkInTime = rs.getTimestamp("check_in_time").toLocalDateTime();
                }
            }

            // 2. 计费：晚数 + 房费
            LocalDateTime out = LocalDateTime.now();
            long hours = Duration.between(checkInTime, out).toHours();
            int nights = (int) Math.max(1, Math.ceil(hours / 24.0));
            BigDecimal roomFee = basePrice.multiply(BigDecimal.valueOf(nights));
            BigDecimal total = roomFee; // demo：押金/其他费/折扣暂为 0，后续在此扩展

            // 3. 入住单置为已退
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE check_in SET status='CHECKED_OUT', actual_check_out=NOW() WHERE id=?")) {
                ps.setInt(1, checkinId);
                ps.executeUpdate();
            }

            // 4. 房间：空闲 + 脏房（退房即脏，需要保洁后才能再卖）
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE room SET status='FREE', clean_status='DIRTY', version=version+1 WHERE id=?")) {
                ps.setInt(1, roomId);
                ps.executeUpdate();
            }

            // 5. 落账单
            String billNo = "B" + out.format(NO_FMT);
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO bill(bill_no, checkin_id, room_fee, total_amount, pay_method, status, settle_time) " +
                    "VALUES(?,?,?,?,'CASH','PAID',NOW())")) {
                ps.setString(1, billNo);
                ps.setInt(2, checkinId);
                ps.setBigDecimal(3, roomFee);
                ps.setBigDecimal(4, total);
                ps.executeUpdate();
            }

            c.commit();

            Map<String, Object> res = new HashMap<>();
            res.put("billNo", billNo);
            res.put("roomNo", roomNo);
            res.put("nights", nights);
            res.put("roomFee", roomFee);
            res.put("total", total);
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
}
