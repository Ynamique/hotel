-- ============================================================
-- 酒店客房管理系统 数据库脚本（参考用）
-- 说明：程序启动时会自动建库建表+灌种子（见 SchemaInit.java），
--       本文件供手动初始化 / 查看表结构使用，两者内容一致。
-- 房态核心设计：status(占用) + clean_status(清洁) + maintenance(维修) 三字段正交。
-- ============================================================

DROP DATABASE IF EXISTS hotel_ms;
CREATE DATABASE hotel_ms DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE hotel_ms;

-- 1. 房型
CREATE TABLE room_type (
  id          INT PRIMARY KEY AUTO_INCREMENT,
  type_name   VARCHAR(32) NOT NULL UNIQUE COMMENT '房型名',
  base_price  DECIMAL(10,2) NOT NULL COMMENT '门市价/晚',
  bed_type    VARCHAR(16) DEFAULT '1.8m大床',
  capacity    TINYINT NOT NULL DEFAULT 2,
  area        DECIMAL(5,1) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2. 房间（房态三字段都在这里）
CREATE TABLE room (
  id           INT PRIMARY KEY AUTO_INCREMENT,
  room_no      VARCHAR(10) NOT NULL UNIQUE COMMENT '房间号',
  type_id      INT NOT NULL,
  floor        TINYINT NOT NULL,
  status       ENUM('FREE','RESERVED','OCCUPIED','MAINTENANCE') NOT NULL DEFAULT 'FREE' COMMENT '占用状态',
  clean_status ENUM('CLEAN','DIRTY','CLEANING') NOT NULL DEFAULT 'CLEAN' COMMENT '清洁状态',
  maintenance  TINYINT(1) NOT NULL DEFAULT 0 COMMENT '维修标记 0正常/1维修中',
  version      INT NOT NULL DEFAULT 0,
  remark       VARCHAR(255) DEFAULT NULL,
  CONSTRAINT fk_room_type FOREIGN KEY (type_id) REFERENCES room_type(id),
  INDEX idx_status (status, clean_status, maintenance)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. 客户
CREATE TABLE guest (
  id          INT PRIMARY KEY AUTO_INCREMENT,
  name        VARCHAR(32) NOT NULL,
  id_card     VARCHAR(18) NOT NULL UNIQUE COMMENT '身份证号',
  phone       VARCHAR(20) NOT NULL,
  gender      ENUM('M','F') DEFAULT 'M',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. 入住单（一次入住一条）
CREATE TABLE check_in (
  id                 INT PRIMARY KEY AUTO_INCREMENT,
  checkin_no         VARCHAR(32) NOT NULL UNIQUE,
  guest_id           INT NOT NULL,
  room_id            INT NOT NULL,
  check_in_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expected_check_out DATETIME NOT NULL,
  actual_check_out   DATETIME DEFAULT NULL,
  status             ENUM('IN_HOUSE','CHECKED_OUT') NOT NULL DEFAULT 'IN_HOUSE',
  CONSTRAINT fk_ci_guest FOREIGN KEY (guest_id) REFERENCES guest(id),
  CONSTRAINT fk_ci_room  FOREIGN KEY (room_id)  REFERENCES room(id),
  INDEX idx_room_status (room_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. 预定单（美团/携程等渠道提前订房）
CREATE TABLE booking (
  id                 INT PRIMARY KEY AUTO_INCREMENT,
  booking_no         VARCHAR(32) NOT NULL UNIQUE,
  guest_id           INT NOT NULL,
  room_id            INT NOT NULL,
  channel            VARCHAR(20) NOT NULL COMMENT '预定渠道',
  check_in_date      DATETIME NOT NULL COMMENT '预抵时间',
  expected_check_out DATETIME NOT NULL COMMENT '预离时间',
  status             ENUM('RESERVED','CHECKED_IN','CANCELLED') NOT NULL DEFAULT 'RESERVED',
  created_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_bk_guest FOREIGN KEY (guest_id) REFERENCES guest(id),
  CONSTRAINT fk_bk_room  FOREIGN KEY (room_id)  REFERENCES room(id),
  INDEX idx_bk_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 6. 账单
CREATE TABLE bill (
  id            INT PRIMARY KEY AUTO_INCREMENT,
  bill_no       VARCHAR(32) NOT NULL UNIQUE,
  checkin_id    INT NOT NULL,
  room_fee      DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '房费=单价×晚数',
  other_fee     DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  deposit       DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  discount      DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  total_amount  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '实收',
  pay_method    ENUM('CASH','CARD','WECHAT','ALIPAY') DEFAULT 'CASH',
  status        ENUM('UNPAID','PAID') NOT NULL DEFAULT 'UNPAID',
  settle_time   DATETIME DEFAULT NULL,
  CONSTRAINT fk_bill_ci FOREIGN KEY (checkin_id) REFERENCES check_in(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 种子数据
INSERT INTO room_type(type_name, base_price, bed_type, capacity, area) VALUES
('标准间', 268.00, '1.2m双床', 2, 25.0),
('大床房', 328.00, '1.8m大床', 2, 28.0),
('家庭套房', 588.00, '2.0m大床', 4, 45.0);

INSERT INTO room(room_no, type_id, floor) VALUES
('8001',1,8),('8002',1,8),('8003',1,8),('8004',1,8),('8005',1,8),('8006',1,8),('8007',1,8),('8008',1,8),
('8009',2,8),('8010',2,8),('8011',2,8),('8012',2,8),('8013',2,8),('8014',2,8),('8015',2,8),('8016',2,8),
('8017',1,8),('8018',1,8),('8019',1,8),('8020',1,8),('8021',1,8),('8022',1,8),('8023',1,8),('8024',1,8),
('8025',3,8),('8026',3,8),('8027',3,8),('8028',3,8),('8029',3,8),('8030',3,8),('8031',3,8),('8032',3,8);
