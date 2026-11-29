package com.hotel;

import com.hotel.db.Config;
import com.hotel.db.SchemaInit;
import com.hotel.web.ApiServer;

/**
 * 启动入口：先初始化数据库（建库建表+种子，幂等），再启动 HTTP 服务。
 */
public class Main {

    public static void main(String[] args) throws Exception {
        try {
            SchemaInit.init();
        } catch (Exception e) {
            System.err.println(">>> 数据库初始化失败！");
            System.err.println(">>> 请确认：1) MySQL 已启动  2) db.properties 中账号密码正确");
            System.err.println(">>> 原因：" + e.getMessage());
            System.exit(1);
        }
        new ApiServer().start(Config.get().serverPort);
    }
}
