# 新迪亚酒店客房管理系统（B/S 版）

Java + MySQL 的 B/S 版酒店客房管理系统，仿**酒店小程序**模式：**同一个登录页，靠登录账号分层**，管理员和住客进入各自不同的功能界面。

## 登录分层逻辑（核心）

- **管理员**：前台用 `admin / 123456` 登录 → 进入管理端（房态/入住/退房/信箱）
- **住客**：前台先为其**办理入住**（录入姓名、身份证、手机号）后，系统**自动生成住客账号**：
  - 用户名 = **房间号**
  - 密码 = **手机号**
  - 退房后账号自动失效

住客账号**不单独建表**，直接从在住记录推导，天然与入住/退房联动。

## 页面

| 页面 | 角色 | 功能 |
|---|---|---|
| `index.html` | 公共 | 欢迎登录（酒店背景图 + 品牌名） |
| `admin.html` | 管理员 | 房态总览（实时刷新、免打扰/待清洁标记） |
| `admin_checkin.html` | 管理员 | 入住办理（空闲/已预订房间转入住） |
| `admin_booking.html` | 管理员 | 房间预定（美团/携程等渠道，房间置为已预订） |
| `admin_checkout.html` | 管理员 | 办理退房（按实际时长计费） |
| `admin_customers.html` | 管理员 | 客户信息查看（在店客户实名台账，退房自动清理） |
| `admin_mailbox.html` | 管理员 | 管理员信箱（客房服务请求 → 完成即清理） |
| `guest.html` | 住客 | 我的房间 + 客房服务（打扫/免打扰/送物） |

## 技术方案

- **后端**：Java（JDK 内置 `HttpServer`，零框架依赖），JDBC 直连 MySQL，手写事务 + 行锁
- **前端**：原生 HTML/CSS/JS 多页面（无框架、无构建）
- **数据库**：MySQL 8（启动自动建库建表 + 种子数据）
- **唯一外部依赖**：`lib/mysql-connector-j-8.0.33.jar`

## 数据库（8 张表）

`room_type` 房型、`room` 房间（占用/清洁/维修/免打扰）、`guest` 客户、`check_in` 入住单、`booking` 预定单、`bill` 账单、`sys_user` 管理员、`service_request` 客房服务请求。

默认管理员：**admin / 123456**（SHA-256 加盐）

## 如何运行

本机环境已就绪：JDK 在 `D:\soft\Java\jdk-19`，MySQL 在 `D:\soft\mysql-8.0.28-winx64`（root / root）。

1. **启动 MySQL**：双击 `D:\soft\mysql-8.0.28-winx64\start-mysql.bat`，保持窗口不关。
2. **启动系统**：双击本目录 `run.bat`（自动编译 + 启动）。
3. **打开浏览器**：http://localhost:8080

> 数据库账号密码统一在 `db.properties` 里改（默认 root / root）。

## 接口一览（按角色鉴权）

| 方法 | 路径 | 角色 | 说明 |
|---|---|---|---|
| POST | `/api/login` | 公开 | 登录（自动识别管理员/住客） |
| POST | `/api/logout` | 任意 | 登出 |
| GET | `/api/rooms` | 管理员 | 全部房态 |
| POST | `/api/booking` | 管理员 | 房间预定（渠道 + 客人 + 房间） |
| POST | `/api/checkin` | 管理员 | 办理入住（空闲/已预订转入住） |
| POST | `/api/checkout` | 管理员 | 办理退房 |
| GET | `/api/customers` | 管理员 | 在店客户列表（在住 + 已预订） |
| POST | `/api/room/clean` | 管理员 | 保洁完成 |
| GET | `/api/service/list` | 管理员 | 信箱列表 |
| POST | `/api/service/complete` | 管理员 | 完成即清理（打扫联动房间变干净） |
| POST | `/api/service/delete` | 管理员 | 删除服务请求 |
| GET | `/api/myroom` | 住客 | 自己的房间信息 |
| POST | `/api/room/dnd` | 住客 | 免打扰开关（自己的房间） |
| POST | `/api/service/request` | 住客 | 申请打扫/送物（自己的房间） |

## 设计要点（答辩话术）

同一登录入口按账号角色分层：管理员与住客进入各自界面；住客账号由入住记录**自动生成**（房间号/手机号），退房自动失效，无需单独建表；房态拆分为占用/清洁/维修/免打扰多维状态，入住退房用**事务 + 行锁**保证并发一致；管理员密码 SHA-256 加盐，接口按角色鉴权；金额统一 `DECIMAL`/`BigDecimal`，时间统一 `DATETIME`。
