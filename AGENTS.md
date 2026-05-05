# 劳动教育实践综合管理系统 — AI 上手指南

> 这份文档写给接手项目的 AI 编码助手或开发者。请在动手修改前**完整读完全文**，尤其是"关键技术细节"和"常见坑"两节。

---

## 一、项目是什么

- **性质**：本科毕业设计（刁博威 · 202228034231 · 指导教师 路成钢）
- **主题**：劳动教育实践综合管理系统
- **形态**：微信小程序（前端）+ Spring Boot 后端 + MySQL
- **角色**：学生 / 教师 / 系统管理员 三级 RBAC
- **核心算法**：Haversine 地理围栏 + 加权学时统计

---

## 二、目录结构

```
420X1000/
├── AGENTS.md                         ← 本文件
├── proposal.docx                     ← 开题报告（功能需求的权威来源）
│
├── backend/                          ← Spring Boot 后端
│   ├── pom.xml
│   ├── src/main/java/com/labor/edu/
│   │   ├── LaborEduApplication.java
│   │   ├── config/            (Web / Jackson / JacksonConfig)
│   │   ├── common/            (R / BizException / UserContext / GlobalHandler)
│   │   ├── controller/        (7 个：Auth / Activity / Checkin / Submission / Stats / Message / Admin)
│   │   ├── service/           (Auth / Activity / Checkin / Submission / Stats / Message / File / Admin)
│   │   ├── entity/            (User / Activity / Enrollment / QrCode / CheckinRecord / Submission / Message)
│   │   ├── mapper/            (对应 7 个实体的 MyBatis-Plus Mapper)
│   │   ├── dto/ActivityVO.java
│   │   ├── util/              (JwtUtil / GeoUtil)
│   │   └── filter/AuthInterceptor.java
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── schema.sql         ← 数据库建表 + 演示数据种子
│   ├── uploads/               ← 学生成果图片存储目录
│   ├── e2e_test.py            ← P2 活动管理自测
│   ├── e2e_p3.py              ← P3 签到自测
│   ├── e2e_p4.py              ← P4 成果评阅自测
│   ├── e2e_p5.py              ← P5 消息+管理员自测
│   └── e2e_smoke.py           ← 全链路冒烟测试
│
└── wxcode/                           ← 微信小程序前端
    ├── project.config.json    (appid=touristappid 游客模式)
    └── miniprogram/
        ├── app.js / app.json / app.wxss
        ├── utils/
        │   ├── api.js         (接口封装)
        │   └── mock.js        (历史保留，实际已走真后端)
        ├── assets/icons/      (150 个 SVG 图标 + 10 个 tabBar PNG)
        └── pages/
            ├── landing/                 ← 启动选角色页（首页）
            ├── home/                    ← 学生端 tab1
            ├── activities/              ← tab2 活动列表
            ├── activity-detail/         ← 活动详情
            ├── checkin/                 ← tab3 签到（真实 <map> 组件）
            ├── checkin-success/         ← 签到成功页
            ├── upload/                  ← 成果上传
            ├── messages/                ← tab4 消息
            ├── my/                      ← tab5 个人中心（按角色分 3 种内容）
            ├── teacher-dashboard/       ← 教师工作台
            ├── teacher-publish/         ← 发布活动
            ├── teacher-review/          ← 成果评阅
            ├── teacher-data/            ← 数据看板
            ├── teacher-attendance/      ← 考勤名单
            ├── admin-dashboard/         ← 管理员工作台（独立于教师）
            ├── admin-users/             ← 用户管理
            ├── admin-permissions/       ← 权限矩阵
            └── admin-maintenance/       ← 系统维护
```

---

## 三、启动步骤（从零开始）

### 1. 环境要求

| 组件 | 最低版本 | 说明 |
|---|---|---|
| JDK | 11 | 项目用 OpenJDK 11.0.26 测试通过。不要升到 17+（Spring Boot 2.7 不兼容） |
| Maven | 3.6+ | 3.9.x 最佳 |
| MySQL | 8.0+ | 9.x 也可，协议兼容 |
| 微信开发者工具 | 最新稳定版 | Mac/Windows 均可 |
| Python 3 | 可选 | 仅运行自测脚本时需要 |

### 2. 初始化数据库

```bash
# 确认 MySQL 已运行（Mac: brew services start mysql）
mysql -uroot < backend/src/main/resources/schema.sql
```

脚本执行完会：
- 创建 `labor_edu` 库
- 建 7 张业务表
- 插入演示数据：6 用户（1 管理员 / 2 教师 / 3 学生）、4 活动、9 报名、2 签到、2 成果提交、3 消息

**默认账号**（无密码，走微信 openid 模拟）：

| 角色 | mock openid |
|---|---|
| 学生（陈思远） | `mock_student_001` |
| 学生（李雨桐） | `mock_student_002` |
| 学生（张浩然） | `mock_student_003` |
| 教师（路成钢） | `mock_teacher_001` |
| 教师（王老师） | `mock_teacher_002` |
| 管理员 | `mock_admin_001` |

### 3. 启动后端

```bash
cd backend
mvn spring-boot:run
```

启动成功看到：
```
Tomcat started on port(s): 8088 (http) with context path '/api'
Started LaborEduApplication in ... seconds
```

**注意**：默认占 8088 端口（不是 8080，因为 8080 常被占用）。配置位置：`backend/src/main/resources/application.yml`

### 4. 启动前端

1. 用微信开发者工具打开 `wxcode/` 目录（不是 wxcode/miniprogram/，是外层 wxcode/，里面有 `project.config.json`）
2. AppID 选"测试号"或保持 `touristappid`
3. 点编译，进入启动页
4. 选一个角色（学生 / 教师 / 管理员）→ 对应工作台

**重要**：小程序调用 localhost 接口需要项目设置里勾选"不校验合法域名"。`project.config.json` 里 `urlCheck: false` 已经配好。

### 5. 跑自测（可选）

```bash
cd backend
python3 e2e_test.py      # P2 活动管理  17 tests
python3 e2e_p3.py        # P3 签到/围栏  21 tests
python3 e2e_p4.py        # P4 成果评阅  24 tests
python3 e2e_p5.py        # P5 消息+管理 22 tests
python3 e2e_smoke.py     # 全链路冒烟   21 tests
```

全绿表示后端正常。

---

## 四、关键技术细节

### 后端技术栈
```
Spring Boot 2.7.18
├── spring-boot-starter-web          (Tomcat 9 + Jackson)
├── spring-boot-starter-validation
├── mybatis-plus-boot-starter 3.5.5
├── mysql-connector-j
├── jjwt 0.11.5                      (JWT 签发/校验)
├── lombok
└── hutool-all 5.8.25                (HTTP 客户端 + JSON)
```

### 认证鉴权
- **登录**：`POST /api/auth/login` 传 `code` 调微信 `code2Session` 换 openid（dev 模式下 `code` 直接当 openid）
- **开发登录**：`POST /api/auth/dev-login` 传 `mockOpenid`，用于演示时一键切角色
- **JWT**：`JwtUtil` 签发，secret 在 `application.yml.labor.jwt.secret`，有效期默认 7 天
- **拦截**：`AuthInterceptor` 校验 `Authorization: Bearer <token>`，除 `/auth/login`、`/auth/dev-login`、`/files/**` 外全部拦截
- **上下文**：通过过后往 `UserContext`（ThreadLocal）里塞 `userId` 和 `role`，Service 层用 `UserContext.isTeacher()` 等判断权限

### 核心算法
1. **Haversine 距离**：`backend/.../util/GeoUtil.java`
   ```java
   distance = 2R × arcsin(√(sin²(Δφ/2) + cosφ₁cosφ₂sin²(Δλ/2)))
   ```
2. **学时加权**：`SubmissionService.addStudentHours`
   ```
   gained = baseHours × qualityFactor × (score / 100)
   newTotal = oldTotal + gained (保留 1 位小数)
   ```

### 签到防作弊三重验证
1. **时间窗口**：`qr_code.valid_from / valid_to` 校验 `now ∈ [from, to]`
2. **地理围栏**：计算当前坐标到活动坐标的 Haversine 距离，≤ `geoRadius`（默认 100m）通过
3. **必须已报名**：`enrollment` 表 `status='enrolled'` 才允许签到
4. **防重复**：同一学生同一活动只能成功签到一次（`CheckinRecord` 业务逻辑判断，不是唯一键）

### 文件存储
- 学生成果图片上传到 `backend/uploads/YYYY-MM-DD/xxx.png`
- 静态资源映射 `/api/files/**` → 本地 `${user.dir}/uploads/`
- 生产环境应换成 OSS/COS

### 角色权限（RBAC 硬编码）
见 `AdminService.permissionMatrix()`：

| feature key | student | teacher | admin |
|---|:-:|:-:|:-:|
| activity.view | ✓ | ✓ | ✓ |
| activity.enroll | ✓ | | |
| activity.checkin | ✓ | | |
| activity.submit | ✓ | | |
| activity.publish | | ✓ | ✓ |
| activity.review | | ✓ | ✓ |
| activity.qrcode | | ✓ | ✓ |
| stats.personal | ✓ | | |
| stats.teaching | | ✓ | ✓ |
| stats.global | | | ✓ |
| user.manage | | | ✓ |
| system.maintain | | | ✓ |

---

## 五、前端架构要点

### 路由流转
```
[启动] → pages/landing (选角色)
  ├─ 学生 → switchTab → pages/home (tabBar)
  ├─ 教师 → redirectTo → pages/teacher-dashboard
  └─ 管理员 → redirectTo → pages/admin-dashboard

[tabBar 5 个]：首页 / 活动 / 打卡 / 消息 / 我的
其中"我的"页 (pages/my) 根据 user.role 动态渲染 3 种内容：
  - student: 学时环 + 分类占比 + 实践记录
  - teacher: 教学 KPI + 4 个教师入口
  - admin: 系统 KPI + 4 个管理员入口
```

### 接口调用
- 全部走 `getApp().request({ url, method, data })`，自动带 `Authorization: Bearer <token>`
- 常用封装在 `utils/api.js`
- 后端地址写死在 `app.js`: `baseUrl: 'http://localhost:8088/api'` — 换环境改这里

### 图标系统
- `assets/icons/<name>-<color>.svg` 共 150 个（25 形状 × 6 色）
- 色号：`brand`(绿) / `ink`(深黑) / `ink-2`(中灰) / `ink-3`(浅灰) / `white` / `accent`(琥珀)
- 用法：`<image class="ic ic-28" src="/assets/icons/bell-brand.svg"/>`
- tabBar 用 PNG（微信要求），位于同目录下 10 张 81×81 文件

### 胶囊避让
微信右上角"胶囊按钮"（... + ○）是系统级悬浮 UI 不可移动。页面头部不应放交互元素到右上区域。所有 dashboard 头部都用：
```js
const cap = wx.getMenuButtonBoundingClientRect();
const spacer = Math.max(0, (cap.bottom - sys.statusBarHeight) * 2);  // rpx
// WXML: <view style="height: {{capsuleSpacer}}rpx;"/>
```

---

## 六、常见坑（踩过的）

| 现象 | 原因 | 解决 |
|---|---|---|
| 编译报 `assets/icons/home.png 未找到` | tabBar 要求 PNG 存在 | 10 张 PNG 已生成在 `assets/icons/`，保持不删 |
| 活动发布接口返回 500 | LocalDateTime 默认只认 ISO 格式 | `JacksonConfig.java` 已自定义为 `yyyy-MM-dd HH:mm:ss` |
| 上传图片失败 `No such file or directory` | `./uploads` 相对路径被 Tomcat 解析成临时目录 | `application.yml` 用 `${user.dir}/uploads` 绝对路径 |
| `<map>` 上的自定义浮层看不见 | map 是原生组件，普通 view 被盖住 | 用 `<cover-view>` / `<cover-image>` 替代 |
| 端口 8080 被占 | 本机已有其他 Java 服务 | 项目改成 8088，改端口同步 `baseUrl` |
| `wx.getLocation` 在开发者工具返回北京坐标 | 模拟器默认位置 | 工具栏 → 模拟位置 → 输 34.7525, 113.625（活动所在地） |
| 模拟器里 `<map>` 空白 | 无 | 一般能渲染；不行就点刷新按钮，或上真机测 |

---

## 七、开题报告 vs 实现覆盖

见开题报告第 3.2 节"主要研究内容"，实现情况：

| 模块 | 完成度 |
|---|---|
| ① 活动管理（发布/状态） | ✅ |
| ② 学生参与 + 智能打卡（扫码 + 定位 + Haversine + 时间戳） | ✅ |
| ③ 考勤 + 学时统计（按个人/学院 + 图表）| ✅ 按班级维度未做 |
| ④ 过程记录 + 评阅 + 个人档案 | ✅ |
| ⑤ 通知互动（站内信）| ✅ 订阅消息未接 |
| 三角色 RBAC | ✅ |
| JWT 鉴权 | ✅ |
| Haversine + 学时加权算法 | ✅ |
| Redis 缓存 | ❌ 论文里写"预留" |
| Docker 部署 | ❌ 未做 |
| 微服务 | ❌ 单体（开题也允许选择） |
| Excel 导出 | ⚠️ 做了 CSV 复制到剪贴板 |

---

## 八、改动项目时请注意

1. **动数据库 schema** → 同步改 `schema.sql` 和对应 entity + mapper
2. **加接口** → 5 步：Entity → Mapper → Service → Controller → 在拦截器白名单决定是否需要登录
3. **前端加页面** → 记得在 `app.json.pages` 数组里注册
4. **用户角色扩展** → `AdminService.permissionMatrix` 要同步更新权限矩阵
5. **改后端端口** → 同步改 `wxcode/miniprogram/app.js` 里的 `baseUrl`
6. **自测** → 改完核心逻辑后跑一遍 `e2e_smoke.py` 验证全链路不坏

---

## 九、答辩演示脚本（推荐）

1. 打开小程序 → **启动页选角色** ← 首个记忆点
2. 选"学生" → 首页 → 看"本学期学时" + "推荐活动"
3. 点"活动" Tab → 选一个活动 → 点"立即报名"（Toast 成功 + 消息 Tab 小红点）
4. 点"打卡" Tab → 看 **真实地图 + 绿色围栏** → 教师生成的活动码 → 签到成功
5. 点"成果上传" → 选图 + 填心得 → 提交
6. 回"我的" → 点"切换身份（答辩演示）" → 选"教师"
7. 教师工作台 → "成果评阅" → 打分 → 学生自动加学时 + 收消息
8. 再切"管理员" → 管理员工作台 → **权限控制矩阵**（开题要求的重点）+ **系统维护**（一键重置演示数据）

---

## 十、联系信息

- 学生：刁博威 · 202228034231 · HB 软件 222 班
- 指导：路成钢 · 工号 9627 · 工程师
- 学院：智能感知与仪器学院（中原彼得堡航空学院）
- 专业：软件工程
