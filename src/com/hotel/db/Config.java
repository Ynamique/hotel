package com.hotel.db;

import java.io.FileInputStream;
import java.util.Properties;

/**
 * 读取根目录 db.properties，未配置时使用默认值。
 * 所有配置集中在这一处，改密码/端口无需改代码。
 */
public final class Config {

    public final String host;
    public final String port;
    public final String dbName;
    public final String user;
    public final String password;
    public final int serverPort;

    private static final Config INSTANCE = load();

    private Config(Properties p) {
        this.host = p.getProperty("db.host", "localhost");
        this.port = p.getProperty("db.port", "3306");
        this.dbName = p.getProperty("db.name", "hotel_ms");
        this.user = p.getProperty("db.user", "root");
        this.password = p.getProperty("db.password", "root");
        this.serverPort = Integer.parseInt(p.getProperty("server.port", "8080"));
    }

    public static Config get() {
        return INSTANCE;
    }

    /** 带库名的连接串（业务查询用） */
    public String jdbcUrl() {
        return "jdbc:mysql://" + host + ":" + port + "/" + dbName
                + "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
                + "&useSSL=false&allowPublicKeyRetrieval=true";
    }

    /** 不带库名的连接串（首次建库用） */
    public String serverUrl() {
        return "jdbc:mysql://" + host + ":" + port
                + "/?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
                + "&useSSL=false&allowPublicKeyRetrieval=true";
    }

    private static Config load() {
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream("db.properties")) {
            p.load(in);
        } catch (Exception ignored) {
            // 找不到文件则用默认值（默认 root/root）
        }
        return new Config(p);
    }
}
