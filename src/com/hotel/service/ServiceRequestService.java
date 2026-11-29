package com.hotel.service;

import com.hotel.db.DB;
import com.hotel.model.ServiceRequest;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 客房服务请求：客户端点「申请打扫/送物」按钮 -> 进入管理员信箱 -> 管理员标记完成。
 * 打扫请求完成时，联动把房间清洁状态更新为 CLEAN（数据联动）。
 */
public class ServiceRequestService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 客户端发起服务请求（打扫 / 送物） */
    public void request(int roomId, String type, String content) throws Exception {
        String t = "DELIVERY".equalsIgnoreCase(type) ? "DELIVERY" : "CLEAN";
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO service_request(room_id, type, content) VALUES(?,?,?)")) {
            ps.setInt(1, roomId);
            ps.setString(2, t);
            ps.setString(3, content);
            ps.executeUpdate();
        }
    }

    /** 信箱列表（只显示待处理，倒序） */
    public List<ServiceRequest> list() throws Exception {
        String sql =
                "SELECT s.id, s.room_id, r.room_no, s.type, s.content, s.status, " +
                "       s.created_at, s.completed_at " +
                "FROM service_request s JOIN room r ON r.id = s.room_id " +
                "WHERE s.status='PENDING' " +
                "ORDER BY s.id DESC";
        List<ServiceRequest> list = new ArrayList<>();
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ServiceRequest s = new ServiceRequest();
                s.id = rs.getInt("id");
                s.roomId = rs.getInt("room_id");
                s.roomNo = rs.getString("room_no");
                s.type = rs.getString("type");
                s.content = rs.getString("content");
                s.status = rs.getString("status");
                Timestamp t1 = rs.getTimestamp("created_at");
                Timestamp t2 = rs.getTimestamp("completed_at");
                s.createdAt = t1 == null ? null : t1.toLocalDateTime().format(FMT);
                s.completedAt = t2 == null ? null : t2.toLocalDateTime().format(FMT);
                list.add(s);
            }
        }
        return list;
    }

    /** 完成即清理：删除请求；若为打扫，联动把房间置为已清洁 */
    public void complete(int id) throws Exception {
        Connection c = DB.conn();
        try {
            c.setAutoCommit(false);

            int roomId = 0;
            boolean isClean = false;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT room_id, type FROM service_request WHERE id=? FOR UPDATE")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new BizException("该请求不存在或已处理");
                    }
                    roomId = rs.getInt("room_id");
                    isClean = "CLEAN".equals(rs.getString("type"));
                }
            }

            // 数据联动：打扫完成 -> 房间变已清洁
            if (isClean) {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE room SET clean_status='CLEAN' WHERE id=?")) {
                    ps.setInt(1, roomId);
                    ps.executeUpdate();
                }
            }

            // 完成即清理：直接删除请求记录
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM service_request WHERE id=?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }

            c.commit();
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

    /** 直接删除请求（如误发，无需处理） */
    public void delete(int id) throws Exception {
        try (Connection c = DB.conn();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM service_request WHERE id=?")) {
            ps.setInt(1, id);
            int n = ps.executeUpdate();
            if (n == 0) {
                throw new BizException("该请求不存在");
            }
        }
    }
}
