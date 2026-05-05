-- 劳动教育实践综合管理系统 · 数据库结构
-- MySQL 8.0+ / utf8mb4

DROP DATABASE IF EXISTS labor_edu;
CREATE DATABASE labor_edu DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE labor_edu;

-- 1. 用户（学生 / 教师 / 管理员）
CREATE TABLE `user` (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  openid       VARCHAR(64)  UNIQUE COMMENT '微信 openid；dev 模式下可为 mock_*',
  username     VARCHAR(64)  UNIQUE COMMENT '账号（用于账号密码登录）',
  password     VARCHAR(128) COMMENT '密码（毕设演示版直接明文存储）',
  role         VARCHAR(16)  NOT NULL DEFAULT 'student' COMMENT 'student / teacher / admin',
  name         VARCHAR(64)  NOT NULL,
  student_no   VARCHAR(32)  COMMENT '学号（仅学生）',
  class_name   VARCHAR(64)  COMMENT '班级',
  college      VARCHAR(128) COMMENT '学院',
  phone        VARCHAR(20),
  avatar       VARCHAR(255),
  total_hours  DECIMAL(6,1) NOT NULL DEFAULT 0 COMMENT '累计学时',
  required_hours DECIMAL(6,1) NOT NULL DEFAULT 32 COMMENT '需完成学时',
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_role (role),
  INDEX idx_student_no (student_no)
) ENGINE=InnoDB COMMENT='用户表';

-- 2. 活动
CREATE TABLE activity (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  title        VARCHAR(128) NOT NULL,
  category     VARCHAR(32)  NOT NULL DEFAULT '公益服务' COMMENT '活动类型',
  description  TEXT,
  cover_image  VARCHAR(255),
  location_name VARCHAR(128),
  location_lat DECIMAL(10,7) COMMENT '纬度',
  location_lng DECIMAL(10,7) COMMENT '经度',
  geo_radius   INT NOT NULL DEFAULT 100 COMMENT '地理围栏半径（米）',
  start_time   DATETIME NOT NULL,
  end_time     DATETIME NOT NULL,
  hours        DECIMAL(4,1) NOT NULL DEFAULT 2 COMMENT '基础学时',
  quality_factor DECIMAL(3,2) NOT NULL DEFAULT 1.0 COMMENT '质量系数（评阅后可调）',
  quota        INT NOT NULL DEFAULT 30 COMMENT '名额上限',
  enrolled_count INT NOT NULL DEFAULT 0,
  status       VARCHAR(16) NOT NULL DEFAULT 'open' COMMENT 'draft/open/ongoing/closed',
  created_by   BIGINT NOT NULL COMMENT '教师 user.id',
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_status (status),
  INDEX idx_created_by (created_by)
) ENGINE=InnoDB COMMENT='活动表';

-- 3. 报名
CREATE TABLE enrollment (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  activity_id  BIGINT NOT NULL,
  student_id   BIGINT NOT NULL,
  status       VARCHAR(16) NOT NULL DEFAULT 'enrolled' COMMENT 'enrolled/cancelled',
  enrolled_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_activity_student (activity_id, student_id),
  INDEX idx_student (student_id)
) ENGINE=InnoDB COMMENT='报名表';

-- 4. 活动二维码（每活动一张，教师生成）
CREATE TABLE qr_code (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  activity_id  BIGINT NOT NULL UNIQUE,
  code         VARCHAR(64) NOT NULL UNIQUE COMMENT 'UUID',
  valid_from   DATETIME NOT NULL,
  valid_to     DATETIME NOT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB COMMENT='活动签到二维码';

-- 5. 签到流水
CREATE TABLE checkin_record (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  activity_id  BIGINT NOT NULL,
  student_id   BIGINT NOT NULL,
  checkin_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  method       VARCHAR(16) NOT NULL COMMENT 'scan/manual',
  lat          DECIMAL(10,7),
  lng          DECIMAL(10,7),
  distance     INT COMMENT '与活动地点距离（米）',
  device_id    VARCHAR(64),
  status       VARCHAR(16) NOT NULL DEFAULT 'success' COMMENT 'success/failed',
  fail_reason  VARCHAR(128),
  INDEX idx_activity_student (activity_id, student_id),
  INDEX idx_student (student_id)
) ENGINE=InnoDB COMMENT='签到流水';

-- 6. 成果提交 + 评阅
CREATE TABLE submission (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  activity_id  BIGINT NOT NULL,
  student_id   BIGINT NOT NULL,
  content      TEXT COMMENT '文字反思',
  images       TEXT COMMENT 'JSON 数组：图片 URL 列表',
  submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  score        INT COMMENT '教师打分 0-100',
  comment      VARCHAR(500) COMMENT '教师评语',
  reviewed_by  BIGINT,
  reviewed_at  DATETIME,
  status       VARCHAR(16) NOT NULL DEFAULT 'pending' COMMENT 'pending/reviewed',
  UNIQUE KEY uk_activity_student (activity_id, student_id),
  INDEX idx_status (status)
) ENGINE=InnoDB COMMENT='成果提交与评阅';

-- 7. 活动收藏
CREATE TABLE favorite (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id      BIGINT NOT NULL,
  activity_id  BIGINT NOT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_activity (user_id, activity_id)
) ENGINE=InnoDB COMMENT='活动收藏';

-- 8. 站内消息
CREATE TABLE message (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id      BIGINT NOT NULL COMMENT '接收者',
  type         VARCHAR(32) NOT NULL COMMENT 'activity/review/system',
  title        VARCHAR(128) NOT NULL,
  content      VARCHAR(500),
  related_id   BIGINT COMMENT '关联活动/提交 id',
  is_read      TINYINT NOT NULL DEFAULT 0,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user_read (user_id, is_read),
  INDEX idx_created (created_at DESC)
) ENGINE=InnoDB COMMENT='站内消息';

-- ========== 初始化演示数据 ==========

INSERT INTO `user` (openid, username, password, role, name, student_no, class_name, college, required_hours, total_hours) VALUES
  ('mock_admin_001',    'admin',        '123456', 'admin',   '系统管理员', NULL,           NULL,         '智能感知与仪器学院', 0,  0),
  ('mock_teacher_001',  'lcg',          '123456', 'teacher', '路成钢',     NULL,           NULL,         '智能感知与仪器学院', 0,  0),
  ('mock_teacher_002',  'wang',         '123456', 'teacher', '王老师',     NULL,           NULL,         '智能感知与仪器学院', 0,  0),
  ('mock_student_001',  '202228034231', '123456', 'student', '陈思远',     '202228034231', 'HB软件222',  '智能感知与仪器学院', 32, 18.5),
  ('mock_student_002',  '202228034232', '123456', 'student', '李雨桐',     '202228034232', 'HB软件222',  '智能感知与仪器学院', 32, 12.0),
  ('mock_student_003',  '202228034233', '123456', 'student', '张浩然',     '202228034233', 'HB软件222',  '智能感知与仪器学院', 32, 24.0);

INSERT INTO activity (title, category, description, cover_image, location_name, location_lat, location_lng, geo_radius, start_time, end_time, hours, quota, status, created_by) VALUES
  ('校园绿化养护实践',       '校园服务', '参与校园绿化带除草、修剪与养护。请着运动装，自备水杯。',   'greenery',  '丁香园 B-2 区',            34.7520000, 113.6250000, 100, '2026-04-23 14:00:00', '2026-04-23 17:00:00', 3.0, 180, 'ongoing', 2),
  ('图书馆图书整理志愿服务', '文化服务', '协助图书馆进行图书归位与书架整理。',                       'books',     '主馆 3F 中文图书区',       34.7510000, 113.6240000, 80,  '2026-04-25 09:00:00', '2026-04-25 12:00:00', 3.0, 40,  'open',    1),
  ('社区垃圾分类宣传',       '社会服务', '走进紫金新村社区，开展垃圾分类知识普及与实地宣讲。',       'community', '紫金新村社区',             34.7620000, 113.6350000, 200, '2026-04-27 14:30:00', '2026-04-27 17:30:00', 3.0, 20,  'open',    1),
  ('食堂后厨体验日',         '生活劳动', '走进食堂后厨，体验择菜、配餐与卫生整理等真实劳动。',       'canteen',   '第三食堂',                 34.7530000, 113.6280000, 100, '2026-04-18 10:00:00', '2026-04-18 13:00:00', 3.0, 16,  'closed',  1);

INSERT INTO enrollment (activity_id, student_id, status) VALUES
  (1, 4, 'enrolled'), (1, 5, 'enrolled'), (1, 6, 'enrolled'),
  (2, 4, 'enrolled'),
  (3, 4, 'enrolled'), (3, 5, 'enrolled'),
  (4, 4, 'enrolled'), (4, 5, 'enrolled'), (4, 6, 'enrolled');

UPDATE activity SET enrolled_count = (SELECT COUNT(*) FROM enrollment e WHERE e.activity_id = activity.id AND e.status='enrolled');

INSERT INTO qr_code (activity_id, code, valid_from, valid_to) VALUES
  (1, 'qr-activity-1-demo', '2026-04-22 08:30:00', '2026-04-22 12:00:00'),
  (2, 'qr-activity-2-demo', '2026-04-25 13:30:00', '2026-04-25 17:30:00'),
  (3, 'qr-activity-3-demo', '2026-04-20 14:30:00', '2026-04-20 17:30:00');

INSERT INTO checkin_record (activity_id, student_id, method, lat, lng, distance, status) VALUES
  -- 学生4 (陈思远) 已签到 4 个活动（覆盖 4 个分类，便于分类饼图演示）
  (1, 4, 'scan', 34.7520500, 113.6250500, 8,  'success'),
  (2, 4, 'scan', 34.7510800, 113.6240200, 15, 'success'),
  (3, 4, 'scan', 34.7620300, 113.6350100, 22, 'success'),
  (4, 4, 'scan', 34.7530500, 113.6280500, 12, 'success'),
  -- 学生5 (李雨桐)
  (1, 5, 'scan', 34.7521000, 113.6249000, 18, 'success'),
  (4, 5, 'scan', 34.7531000, 113.6279000, 25, 'success'),
  -- 学生6 (张浩然)
  (1, 6, 'scan', 34.7520200, 113.6250200, 5,  'success');

INSERT INTO submission (activity_id, student_id, content, images, score, comment, reviewed_by, reviewed_at, status) VALUES
  (4, 4, '第一次参加植树活动，学会了种树的基本方法，感受到了劳动带来的成就感。', '[]', 92, '参与度高，反思深刻，表现优秀。', 1, '2026-04-16 10:00:00', 'reviewed'),
  (4, 5, '和同学们一起种下了属于自己的小树苗，希望它茁壮成长。', '[]', NULL, NULL, NULL, NULL, 'pending'),
  (1, 6, '在丁香园参与了绿化养护，体会到园艺工作的辛苦。', '[]', NULL, NULL, NULL, NULL, 'pending');

INSERT INTO message (user_id, type, title, content, related_id) VALUES
  (4, 'activity', '活动即将开始',     '您报名的"校园垃圾分类志愿服务"明天 09:00 开始',           1),
  (4, 'review',   '成果已获评阅',     '您的"义务植树活动"成果获得 92 分评价',                    4),
  (4, 'system',   '欢迎使用',         '欢迎使用劳动教育实践综合管理系统',                        NULL);
