package com.hotel.db;

import java.sql.Connection;
import java.sql.DriverManager;

/**
 * 连接获取。Demo 采用“每次请求新建一个连接”（本地量小完全够用）；
 * 后续上量可在此处替换为连接池（HikariCP），上层代码无需改动。
 */
public final class DB {

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("缺少 MySQL 驱动 jar（lib/mysql-connector-j-*.jar），请先下载", e);
        }
    }

    private DB() {
    }

    /** 连接指定库 */
    public static Connection conn() throws Exception {
        return DriverManager.getConnection(
                Config.get().jdbcUrl(), Config.get().user, Config.get().password);
    }

    /** 连接 MySQL 服务器（不指定库，用于建库） */
    public static Connection connServer() throws Exception {
        return DriverManager.getConnection(
                Config.get().serverUrl(), Config.get().user, Config.get().password);
    }
}
