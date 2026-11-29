package com.hotel.db;

import com.hotel.util.HashUtil;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * 启动时自动建库建表 + 灌入种子数据，幂等（重复启动不会重复插入）。
 * 核心房态设计：status(占用) / clean_status(清洁) / maintenance(维修) / dnd(免打扰)。
 */
public final class SchemaInit {

    private SchemaInit() {
    }

    public static void init() throws Exception {
        // 1. 建库（连服务器，不指定库）
        try (Connection c = DB.connServer(); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE DATABASE IF NOT EXISTS " + Config.get().dbName
                    + " DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci");
        }

        // 2. 建表 + 种子
        try (Connection c = DB.conn(); Statement st = c.createStatement()) {
            st.executeUpdate(CREATE_ROOM_TYPE);
            st.executeUpdate(CREATE_ROOM);
            st.executeUpdate(CREATE_GUEST);
            st.executeUpdate(CREATE_CHECK_IN);
            st.executeUpdate(CREATE_BOOKING);
            st.executeUpdate(CREATE_BILL);
            st.executeUpdate(CREATE_SYS_USER);
            st.executeUpdate(CREATE_SERVICE_REQUEST);

            // 房型/房间种子
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM room_type")) {
                if (rs.next() && rs.getInt(1) == 0) {
                    st.executeUpdate(SEED_ROOM_TYPE);
                    st.executeUpdate(SEED_ROOM);
                }
            }
            // 管理员种子：admin / 123456（SHA-256 加盐）
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sys_user")) {
                if (rs.next() && rs.getInt(1) == 0) {
                    st.executeUpdate("INSERT INTO sys_user(username, password_hash, real_name, role) "
                            + "VALUES('admin','" + HashUtil.sha256("123456") + "','系统管理员','ADMIN')");
                }
            }
        }
        System.out.println("[DB] 数据库就绪：hotel_ms（含管理员 admin/123456 与 24 间房）");
    }

    // ---------------- 建表 SQL ----------------

    private static final String CREATE_ROOM_TYPE =
            "CREATE TABLE IF NOT EXISTS room_type (" +
            " id INT PRIMARY KEY AUTO_INCREMENT," +
            " type_name VARCHAR(32) NOT NULL UNIQUE COMMENT '房型名'," +
            " base_price DECIMAL(10,2) NOT NULL COMMENT '门市价/晚'," +
            " bed_type VARCHAR(16) DEFAULT '1.8m大床'," +
            " capacity TINYINT NOT NULL DEFAULT 2," +
            " area DECIMAL(5,1) DEFAULT NULL" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_ROOM =
            "CREATE TABLE IF NOT EXISTS room (" +
            " id INT PRIMARY KEY AUTO_INCREMENT," +
            " room_no VARCHAR(10) NOT NULL UNIQUE," +
            " type_id INT NOT NULL," +
            " floor TINYINT NOT NULL," +
            " status ENUM('FREE','RESERVED','OCCUPIED','MAINTENANCE') NOT NULL DEFAULT 'FREE' COMMENT '占用状态'," +
            " clean_status ENUM('CLEAN','DIRTY','CLEANING') NOT NULL DEFAULT 'CLEAN' COMMENT '清洁状态'," +
            " maintenance TINYINT(1) NOT NULL DEFAULT 0 COMMENT '维修标记 0正常/1维修中'," +
            " dnd TINYINT(1) NOT NULL DEFAULT 0 COMMENT '免打扰 0关/1开'," +
            " version INT NOT NULL DEFAULT 0," +
            " remark VARCHAR(255) DEFAULT NULL," +
            " CONSTRAINT fk_room_type FOREIGN KEY (type_id) REFERENCES room_type(id)," +
            " INDEX idx_status (status, clean_status, maintenance)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_GUEST =
            "CREATE TABLE IF NOT EXISTS guest (" +
            " id INT PRIMARY KEY AUTO_INCREMENT," +
            " name VARCHAR(32) NOT NULL," +
            " id_card VARCHAR(18) NOT NULL UNIQUE COMMENT '身份证号'," +
            " phone VARCHAR(20) NOT NULL," +
            " gender ENUM('M','F') DEFAULT 'M'," +
            " created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_CHECK_IN =
            "CREATE TABLE IF NOT EXISTS check_in (" +
            " id INT PRIMARY KEY AUTO_INCREMENT," +
            " checkin_no VARCHAR(32) NOT NULL UNIQUE," +
            " guest_id INT NOT NULL," +
            " room_id INT NOT NULL," +
            " check_in_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP," +
            " expected_check_out DATETIME NOT NULL," +
            " actual_check_out DATETIME DEFAULT NULL," +
            " status ENUM('IN_HOUSE','CHECKED_OUT') NOT NULL DEFAULT 'IN_HOUSE'," +
            " CONSTRAINT fk_ci_guest FOREIGN KEY (guest_id) REFERENCES guest(id)," +
            " CONSTRAINT fk_ci_room FOREIGN KEY (room_id) REFERENCES room(id)," +
            " INDEX idx_room_status (room_id, status)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_BOOKING =
            "CREATE TABLE IF NOT EXISTS booking (" +
            " id INT PRIMARY KEY AUTO_INCREMENT," +
            " booking_no VARCHAR(32) NOT NULL UNIQUE," +
            " guest_id INT NOT NULL," +
            " room_id INT NOT NULL," +
            " channel VARCHAR(20) NOT NULL COMMENT '预定渠道'," +
            " check_in_date DATETIME NOT NULL COMMENT '预抵时间'," +
            " expected_check_out DATETIME NOT NULL COMMENT '预离时间'," +
            " status ENUM('RESERVED','CHECKED_IN','CANCELLED') NOT NULL DEFAULT 'RESERVED'," +
            " created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP," +
            " CONSTRAINT fk_bk_guest FOREIGN KEY (guest_id) REFERENCES guest(id)," +
            " CONSTRAINT fk_bk_room FOREIGN KEY (room_id) REFERENCES room(id)," +
            " INDEX idx_bk_status (status)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_BILL =
            "CREATE TABLE IF NOT EXISTS bill (" +
            " id INT PRIMARY KEY AUTO_INCREMENT," +
            " bill_no VARCHAR(32) NOT NULL UNIQUE," +
            " checkin_id INT NOT NULL," +
            " room_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00," +
            " other_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00," +
            " deposit DECIMAL(10,2) NOT NULL DEFAULT 0.00," +
            " discount DECIMAL(10,2) NOT NULL DEFAULT 0.00," +
            " total_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00," +
            " pay_method ENUM('CASH','CARD','WECHAT','ALIPAY') DEFAULT 'CASH'," +
            " status ENUM('UNPAID','PAID') NOT NULL DEFAULT 'UNPAID'," +
            " settle_time DATETIME DEFAULT NULL," +
            " CONSTRAINT fk_bill_ci FOREIGN KEY (checkin_id) REFERENCES check_in(id)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_SYS_USER =
            "CREATE TABLE IF NOT EXISTS sys_user (" +
            " id INT PRIMARY KEY AUTO_INCREMENT," +
            " username VARCHAR(32) NOT NULL UNIQUE," +
            " password_hash VARCHAR(64) NOT NULL COMMENT 'SHA-256(盐+明文)'," +
            " real_name VARCHAR(32) NOT NULL," +
            " role ENUM('ADMIN','FRONT_DESK') NOT NULL DEFAULT 'ADMIN'," +
            " created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_SERVICE_REQUEST =
            "CREATE TABLE IF NOT EXISTS service_request (" +
            " id INT PRIMARY KEY AUTO_INCREMENT," +
            " room_id INT NOT NULL," +
            " type ENUM('CLEAN','DELIVERY') NOT NULL COMMENT 'CLEAN打扫/DELIVERY送物'," +
            " content VARCHAR(255) DEFAULT NULL," +
            " status ENUM('PENDING','COMPLETED') NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING待处理/COMPLETED已完成'," +
            " created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP," +
            " completed_at DATETIME DEFAULT NULL," +
            " CONSTRAINT fk_sr_room FOREIGN KEY (room_id) REFERENCES room(id)," +
            " INDEX idx_sr_status (status)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    // ---------------- 种子数据 ----------------

    private static final String SEED_ROOM_TYPE =
            "INSERT INTO room_type(type_name, base_price, bed_type, capacity, area) VALUES " +
            "('标准间', 268.00, '1.2m双床', 2, 25.0)," +
            "('大床房', 328.00, '1.8m大床', 2, 28.0)," +
            "('家庭套房', 588.00, '2.0m大床', 4, 45.0)";

    private static final String SEED_ROOM =
            "INSERT INTO room(room_no, type_id, floor) VALUES " +
            "('8001',1,8),('8002',1,8),('8003',1,8),('8004',1,8),('8005',1,8),('8006',1,8),('8007',1,8),('8008',1,8)," +
            "('8009',2,8),('8010',2,8),('8011',2,8),('8012',2,8),('8013',2,8),('8014',2,8),('8015',2,8),('8016',2,8)," +
            "('8017',1,8),('8018',1,8),('8019',1,8),('8020',1,8),('8021',1,8),('8022',1,8),('8023',1,8),('8024',1,8)," +
            "('8025',3,8),('8026',3,8),('8027',3,8),('8028',3,8),('8029',3,8),('8030',3,8),('8031',3,8),('8032',3,8)";
}
