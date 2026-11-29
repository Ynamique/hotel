package com.hotel.web;

import com.hotel.service.AuthService;
import com.hotel.service.BookingService;
import com.hotel.service.BizException;
import com.hotel.service.CheckInService;
import com.hotel.service.CheckOutService;
import com.hotel.service.CustomerService;
import com.hotel.service.RoomService;
import com.hotel.service.ServiceRequestService;
import com.hotel.util.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * B/S 层：JDK 内置 HttpServer，零框架依赖。
 *  - /api/*  JSON 接口（按登录账号分层：管理员 / 住客）
 *  - 其它路径 静态文件（web/ 目录）
 */
public class ApiServer {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RoomService roomService = new RoomService();
    private final CheckInService checkInService = new CheckInService();
    private final CheckOutService checkOutService = new CheckOutService();
    private final AuthService authService = new AuthService();
    private final ServiceRequestService serviceRequestService = new ServiceRequestService();
    private final BookingService bookingService = new BookingService();
    private final CustomerService customerService = new CustomerService();

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::handle);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("============================================");
        System.out.println("  新迪亚酒店客房管理系统 已启动");
        System.out.println("  请在浏览器打开： http://localhost:" + port);
        System.out.println("  管理员： admin / 123456");
        System.out.println("  住客：   房间号 / 手机号（入住后自动生成）");
        System.out.println("  按 Ctrl+C 停止");
        System.out.println("============================================");
    }

    private void handle(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();
            System.out.println("[REQ] " + method + " " + path + (tokenOf(ex) != null ? " [token]" : ""));
            if (path.startsWith("/api/")) {
                routeApi(ex, method, path);
            } else {
                serveStatic(ex, path);
            }
        } catch (BizException e) {
            respond(ex, 200, jsonError(e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            respond(ex, 200, jsonError("服务异常：" + e.getMessage()));
        } finally {
            ex.close();
        }
    }

    // ---------------- API 路由 ----------------

    private void routeApi(HttpExchange ex, String method, String path) throws Exception {
        // 登录 / 登出（公开）
        if ("/api/login".equals(path) && "POST".equals(method)) {
            Map<String, String> f = parseForm(readBody(ex));
            String u = f.get("username");
            String p = f.get("password");
            if (u == null || u.trim().isEmpty() || p == null || p.isEmpty()) {
                throw new BizException("请输入用户名和密码");
            }
            respond(ex, 200, jsonOk(authService.login(u.trim(), p)));
            return;
        }
        if ("/api/logout".equals(path) && "POST".equals(method)) {
            authService.logout(tokenOf(ex));
            respond(ex, 200, jsonOk("OK"));
            return;
        }

        // ===== 管理员端接口（需 ADMIN）=====
        if ("/api/rooms".equals(path) && "GET".equals(method)) {
            requireAdmin(ex);
            respond(ex, 200, jsonOk(roomService.listAll()));
            return;
        }
        if ("/api/customers".equals(path) && "GET".equals(method)) {
            requireAdmin(ex);
            respond(ex, 200, jsonOk(customerService.listInHouse()));
            return;
        }
        if ("/api/booking".equals(path) && "POST".equals(method)) {
            requireAdmin(ex);
            Map<String, String> f = parseForm(readBody(ex));
            int roomId = Integer.parseInt(f.get("roomId"));
            String name = f.get("name");
            String idCard = f.get("idCard");
            String phone = f.get("phone");
            String gender = f.getOrDefault("gender", "M");
            String channel = f.getOrDefault("channel", "到店");
            String checkInDate = f.get("checkInDate");
            String expectedOut = f.get("expectedOut");

            if (name == null || name.trim().isEmpty()) throw new BizException("请填写客户姓名");
            if (idCard == null || idCard.trim().isEmpty()) throw new BizException("请填写身份证号");
            if (phone == null || phone.trim().isEmpty()) throw new BizException("请填写手机号");
            if (channel == null || channel.trim().isEmpty()) throw new BizException("请选择预定渠道");
            if (checkInDate == null || checkInDate.trim().isEmpty()) throw new BizException("请填写预抵时间");
            if (expectedOut == null || expectedOut.trim().isEmpty()) throw new BizException("请填写预离时间");

            LocalDateTime in = LocalDateTime.parse(checkInDate.trim(), DTF);
            LocalDateTime out = LocalDateTime.parse(expectedOut.trim(), DTF);
            respond(ex, 200, jsonOk(
                    bookingService.createBooking(roomId, name.trim(), idCard.trim(), phone.trim(),
                            gender, channel.trim(), in, out)));
            return;
        }
        if ("/api/checkin".equals(path) && "POST".equals(method)) {
            requireAdmin(ex);
            Map<String, String> f = parseForm(readBody(ex));
            int roomId = Integer.parseInt(f.get("roomId"));
            String name = f.get("name");
            String idCard = f.get("idCard");
            String phone = f.get("phone");
            String gender = f.getOrDefault("gender", "M");
            String expectedOut = f.get("expectedOut");

            if (name == null || name.trim().isEmpty()) throw new BizException("请填写客户姓名");
            if (idCard == null || idCard.trim().isEmpty()) throw new BizException("请填写身份证号");
            if (phone == null || phone.trim().isEmpty()) throw new BizException("请填写手机号");
            if (expectedOut == null || expectedOut.trim().isEmpty()) throw new BizException("请填写预离时间");

            LocalDateTime out = LocalDateTime.parse(expectedOut.trim(), DTF);
            respond(ex, 200, jsonOk(
                    checkInService.checkIn(roomId, name.trim(), idCard.trim(), phone.trim(), gender, out)));
            return;
        }
        if ("/api/checkout".equals(path) && "POST".equals(method)) {
            requireAdmin(ex);
            Map<String, String> f = parseForm(readBody(ex));
            int checkinId = Integer.parseInt(f.get("checkinId"));
            respond(ex, 200, jsonOk(checkOutService.checkOut(checkinId)));
            return;
        }
        if ("/api/room/clean".equals(path) && "POST".equals(method)) {
            requireAdmin(ex);
            Map<String, String> f = parseForm(readBody(ex));
            int roomId = Integer.parseInt(f.get("roomId"));
            roomService.markClean(roomId);
            respond(ex, 200, jsonOk("OK"));
            return;
        }
        if ("/api/service/list".equals(path) && "GET".equals(method)) {
            requireAdmin(ex);
            respond(ex, 200, jsonOk(serviceRequestService.list()));
            return;
        }
        if ("/api/service/complete".equals(path) && "POST".equals(method)) {
            requireAdmin(ex);
            Map<String, String> f = parseForm(readBody(ex));
            int id = Integer.parseInt(f.get("id"));
            serviceRequestService.complete(id);
            respond(ex, 200, jsonOk("OK"));
            return;
        }
        if ("/api/service/delete".equals(path) && "POST".equals(method)) {
            requireAdmin(ex);
            Map<String, String> f = parseForm(readBody(ex));
            int id = Integer.parseInt(f.get("id"));
            serviceRequestService.delete(id);
            respond(ex, 200, jsonOk("OK"));
            return;
        }

        // ===== 住客端接口（需 GUEST）=====
        if ("/api/myroom".equals(path) && "GET".equals(method)) {
            AuthService.Session s = requireGuest(ex);
            respond(ex, 200, jsonOk(roomService.myRoom(s.checkinId)));
            return;
        }
        if ("/api/room/dnd".equals(path) && "POST".equals(method)) {
            AuthService.Session s = requireGuest(ex);
            Map<String, String> f = parseForm(readBody(ex));
            int dnd = Integer.parseInt(f.getOrDefault("dnd", "0"));
            roomService.setDnd(s.roomId, dnd);
            respond(ex, 200, jsonOk("OK"));
            return;
        }
        if ("/api/service/request".equals(path) && "POST".equals(method)) {
            AuthService.Session s = requireGuest(ex);
            Map<String, String> f = parseForm(readBody(ex));
            String type = f.getOrDefault("type", "CLEAN");
            String content = f.get("content");
            serviceRequestService.request(s.roomId, type, content);
            respond(ex, 200, jsonOk("OK"));
            return;
        }

        respond(ex, 404, jsonError("接口不存在：" + path));
    }

    // ---------------- 鉴权 ----------------

    private void requireAdmin(HttpExchange ex) {
        AuthService.Session s = authService.session(tokenOf(ex));
        if (s == null || !"ADMIN".equals(s.role)) {
            throw new BizException("请先登录");
        }
    }

    private AuthService.Session requireGuest(HttpExchange ex) {
        AuthService.Session s = authService.session(tokenOf(ex));
        if (s == null || !"GUEST".equals(s.role)) {
            throw new BizException("请先登录");
        }
        return s;
    }

    private String tokenOf(HttpExchange ex) {
        return ex.getRequestHeaders().getFirst("X-Token");
    }

    // ---------------- 静态文件 ----------------

    private void serveStatic(HttpExchange ex, String path) throws IOException {
        String file = path.startsWith("/") ? path.substring(1) : path;
        if (file.isEmpty()) {
            file = "index.html";
        }
        if (file.contains("..")) {
            respond(ex, 403, jsonError("Forbidden"));
            return;
        }
        File f = new File("web", file);
        if (!f.exists() || !f.isFile()) {
            byte[] notFound = "404 Not Found".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            ex.sendResponseHeaders(404, notFound.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(notFound);
            }
            return;
        }
        respondFile(ex, 200, Files.readAllBytes(f.toPath()), contentType(file));
    }

    // ---------------- 工具 ----------------

    private void respond(HttpExchange ex, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void respondFile(HttpExchange ex, int code, byte[] bytes, String contentType) throws IOException {
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String readBody(HttpExchange ex) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (InputStream in = ex.getRequestBody()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
        }
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    private Map<String, String> parseForm(String body) {
        Map<String, String> m = new HashMap<>();
        if (body == null || body.isEmpty()) {
            return m;
        }
        for (String kv : body.split("&")) {
            if (kv.isEmpty()) {
                continue;
            }
            int i = kv.indexOf('=');
            String k = i < 0 ? kv : kv.substring(0, i);
            String v = i < 0 ? "" : kv.substring(i + 1);
            m.put(decode(k), decode(v));
        }
        return m;
    }

    private String decode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private String contentType(String name) {
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".js"))   return "application/javascript; charset=utf-8";
        if (name.endsWith(".css"))  return "text/css; charset=utf-8";
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".png"))  return "image/png";
        if (name.endsWith(".ico"))  return "image/x-icon";
        return "application/octet-stream";
    }

    private String jsonOk(Object data) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", 0);
        m.put("data", data);
        return Json.toJson(m);
    }

    private String jsonError(String msg) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", 1);
        m.put("msg", msg);
        return Json.toJson(m);
    }
}
