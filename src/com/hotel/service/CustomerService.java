package com.hotel.service;

import com.hotel.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 客户信息查看：当前在店客户（在住 + 已预订）的实名台账。
 * 入住/预定登记后自动出现在这里，退房后自动从列表消失（保护隐私）。
 */
public class CustomerService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 在住客户 + 已预订客户，按房号排序 */
    public List<Map<String, Object>> listInHouse() throws Exception {
        String sql =
                "SELECT g.name, g.gender, g.phone, g.id_card, r.room_no, '在住' AS source, " +
                "       ci.check_in_time AS stime, ci.expected_check_out AS etime " +
                "FROM check_in ci JOIN guest g ON g.id = ci.guest_id JOIN room r ON r.id = ci.room_id " +
                "WHERE ci.status='IN_HOUSE' " +
                "UNION ALL " +
                "SELECT g.name, g.gender, g.phone, g.id_card, r.room_no, '已预订' AS source, " +
                "       bk.check_in_date AS stime, bk.expected_check_out AS etime " +
                "FROM booking bk JOIN guest g ON g.id = bk.guest_id JOIN room r ON r.id = bk.room_id " +
                "WHERE bk.status='RESERVED' " +
                "ORDER BY room_no";

        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new HashMap<>();
                m.put("name", rs.getString("name"));
                m.put("gender", "M".equals(rs.getString("gender")) ? "男" : "女");
                m.put("phone", rs.getString("phone"));
                m.put("idCard", rs.getString("id_card"));
                m.put("roomNo", rs.getString("room_no"));
                m.put("source", rs.getString("source"));
                Timestamp st = rs.getTimestamp("stime");
                Timestamp et = rs.getTimestamp("etime");
                m.put("startTime", st == null ? null : st.toLocalDateTime().format(FMT));
                m.put("endTime", et == null ? null : et.toLocalDateTime().format(FMT));
                list.add(m);
            }
        }
        return list;
    }
}
