package com.labor.edu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.labor.edu.common.BizException;
import com.labor.edu.common.UserContext;
import com.labor.edu.entity.User;
import com.labor.edu.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserMapper userMapper;
    private final ActivityMapper activityMapper;
    private final CheckinRecordMapper checkinRecordMapper;
    private final SubmissionMapper submissionMapper;
    private final javax.sql.DataSource dataSource;

    private void requireAdmin() {
        if (!UserContext.isAdmin()) throw new BizException(403, "仅管理员");
    }

    public List<User> listUsers(String role, String keyword) {
        requireAdmin();
        LambdaQueryWrapper<User> w = new LambdaQueryWrapper<>();
        if (role != null && !role.isEmpty()) w.eq(User::getRole, role);
        if (keyword != null && !keyword.isEmpty()) {
            w.and(x -> x.like(User::getName, keyword)
                    .or().like(User::getStudentNo, keyword)
                    .or().like(User::getClassName, keyword));
        }
        w.orderByAsc(User::getRole).orderByAsc(User::getId);
        return userMapper.selectList(w);
    }

    public User createUser(User u) {
        requireAdmin();
        if (u.getName() == null || u.getName().isEmpty()) throw new BizException("姓名必填");
        if (u.getRole() == null) u.setRole("student");
        if (u.getOpenid() == null || u.getOpenid().isEmpty()) {
            u.setOpenid("mock_" + u.getRole() + "_" + System.currentTimeMillis());
        }
        if (u.getRequiredHours() == null) u.setRequiredHours(new BigDecimal("32"));
        if (u.getTotalHours() == null) u.setTotalHours(BigDecimal.ZERO);
        userMapper.insert(u);
        return u;
    }

    /** 批量导入：txt 每行一条 "学号,姓名,班级" */
    public Map<String, Object> batchImport(String csv) {
        requireAdmin();
        if (csv == null || csv.isEmpty()) throw new BizException("数据为空");
        int ok = 0, skip = 0;
        List<String> failReasons = new ArrayList<>();
        for (String line : csv.split("\\r?\\n")) {
            if (line.trim().isEmpty()) continue;
            String[] parts = line.split(",");
            if (parts.length < 2) { failReasons.add(line + " （字段不足）"); continue; }
            String studentNo = parts[0].trim();
            String name = parts[1].trim();
            String className = parts.length > 2 ? parts[2].trim() : null;
            Long exist = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getStudentNo, studentNo));
            if (exist != null && exist > 0) { skip++; continue; }
            User u = new User();
            u.setRole("student");
            u.setName(name);
            u.setStudentNo(studentNo);
            u.setClassName(className);
            u.setCollege("智能感知与仪器学院");
            u.setOpenid("mock_student_" + studentNo);
            u.setRequiredHours(new BigDecimal("32"));
            u.setTotalHours(BigDecimal.ZERO);
            userMapper.insert(u);
            ok++;
        }
        Map<String, Object> m = new HashMap<>();
        m.put("imported", ok);
        m.put("skipped", skip);
        m.put("failed", failReasons);
        return m;
    }

    public boolean deleteUser(Long id) {
        requireAdmin();
        if (id == 1L) throw new BizException("不能删除系统管理员自己");
        return userMapper.deleteById(id) > 0;
    }

    private static final long BOOT_TIME = System.currentTimeMillis();

    /** 权限矩阵：三角色 × 各功能 */
    public Map<String, Object> permissionMatrix() {
        requireAdmin();
        List<String[]> features = Arrays.asList(
                new String[]{"activity.view",     "浏览活动"},
                new String[]{"activity.enroll",   "报名活动"},
                new String[]{"activity.checkin",  "签到打卡"},
                new String[]{"activity.submit",   "提交成果"},
                new String[]{"activity.publish",  "发布活动"},
                new String[]{"activity.review",   "评阅成果"},
                new String[]{"activity.qrcode",   "生成签到码"},
                new String[]{"stats.personal",    "查看个人学时"},
                new String[]{"stats.teaching",    "教学数据看板"},
                new String[]{"stats.global",      "全局数据统计"},
                new String[]{"user.manage",       "用户管理"},
                new String[]{"system.maintain",   "系统维护"}
        );
        // 矩阵：student / teacher / admin 各能做什么
        Map<String, Set<String>> role2keys = new LinkedHashMap<>();
        role2keys.put("student", new HashSet<>(Arrays.asList(
                "activity.view", "activity.enroll", "activity.checkin",
                "activity.submit", "stats.personal")));
        role2keys.put("teacher", new HashSet<>(Arrays.asList(
                "activity.view", "activity.publish", "activity.review",
                "activity.qrcode", "stats.teaching")));
        role2keys.put("admin", new HashSet<>(Arrays.asList(
                "activity.view", "activity.publish", "activity.review",
                "activity.qrcode", "stats.teaching", "stats.global",
                "user.manage", "system.maintain")));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] f : features) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("key", f[0]);
            row.put("label", f[1]);
            row.put("student", role2keys.get("student").contains(f[0]));
            row.put("teacher", role2keys.get("teacher").contains(f[0]));
            row.put("admin",   role2keys.get("admin").contains(f[0]));
            rows.add(row);
        }
        Map<String, Object> r = new HashMap<>();
        r.put("roles", Arrays.asList(
                Map.of("key", "student", "label", "学生"),
                Map.of("key", "teacher", "label", "教师"),
                Map.of("key", "admin",   "label", "管理员")));
        r.put("features", rows);
        return r;
    }

    /** 系统信息：版本、后端、运行时长、各表记录数 */
    public Map<String, Object> systemInfo() {
        requireAdmin();
        long uptimeSec = (System.currentTimeMillis() - BOOT_TIME) / 1000;
        long d = uptimeSec / 86400, h = (uptimeSec % 86400) / 3600,
             m = (uptimeSec % 3600) / 60, s = uptimeSec % 60;
        String uptime = (d > 0 ? d + "天 " : "") +
                        (h > 0 ? h + "时 " : "") +
                        (m > 0 ? m + "分 " : "") + s + "秒";

        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", "劳动教育实践综合管理系统");
        info.put("version", "v1.0.0 · 毕设演示版");
        info.put("backend", "Spring Boot 2.7.18 + MyBatis-Plus 3.5.5");
        info.put("database", "MySQL · Schema: labor_edu");
        info.put("bootTime", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .format(new java.util.Date(BOOT_TIME)));
        info.put("uptime", uptime);

        Map<String, Object> tables = new LinkedHashMap<>();
        tables.put("user",          userMapper.selectCount(null));
        tables.put("activity",      activityMapper.selectCount(null));
        tables.put("checkin",       checkinRecordMapper.selectCount(null));
        tables.put("submission",    submissionMapper.selectCount(null));
        info.put("tables", tables);

        return info;
    }

    /** 一键重置演示数据（重新跑 schema.sql） */
    public Map<String, Object> resetDemoData() {
        requireAdmin();
        // 只清业务数据，保留 user/activity 种子
        String[] sqls = {
                "DELETE FROM checkin_record",
                "DELETE FROM submission",
                "DELETE FROM message",
                "DELETE FROM qr_code",
                "DELETE FROM enrollment",
                "INSERT INTO enrollment (activity_id, student_id, status) VALUES " +
                        "(1,4,'enrolled'),(1,5,'enrolled'),(1,6,'enrolled')," +
                        "(2,4,'enrolled'),(3,4,'enrolled'),(3,5,'enrolled')," +
                        "(4,4,'enrolled'),(4,5,'enrolled'),(4,6,'enrolled')",
                "INSERT INTO checkin_record (activity_id, student_id, method, lat, lng, distance, status) VALUES " +
                        "(1, 4, 'scan', 34.7520500, 113.6250500, 8,  'success')," +
                        "(2, 4, 'scan', 34.7510800, 113.6240200, 15, 'success')," +
                        "(3, 4, 'scan', 34.7620300, 113.6350100, 22, 'success')," +
                        "(4, 4, 'scan', 34.7530500, 113.6280500, 12, 'success')," +
                        "(1, 5, 'scan', 34.7521000, 113.6249000, 18, 'success')," +
                        "(4, 5, 'scan', 34.7531000, 113.6279000, 25, 'success')," +
                        "(1, 6, 'scan', 34.7520200, 113.6250200, 5,  'success')",
                "INSERT INTO submission (activity_id, student_id, content, images, score, comment, reviewed_by, reviewed_at, status) VALUES " +
                        "(4, 4, '第一次参加植树活动，学会了种树的基本方法。', '[]', 92, '参与度高，反思深刻，表现优秀。', 1, NOW(), 'reviewed')," +
                        "(4, 5, '和同学们一起种下了属于自己的小树苗。', '[]', NULL, NULL, NULL, NULL, 'pending')," +
                        "(1, 6, '在丁香园参与了绿化养护，体会到园艺工作的辛苦。', '[]', NULL, NULL, NULL, NULL, 'pending')",
                "UPDATE activity SET enrolled_count = (SELECT COUNT(*) FROM enrollment e " +
                        "WHERE e.activity_id = activity.id AND e.status='enrolled')",
                "UPDATE user SET total_hours = CASE id WHEN 4 THEN 18.5 WHEN 5 THEN 12.0 " +
                        "WHEN 6 THEN 24.0 ELSE total_hours END WHERE role='student'"
        };
        int n = 0;
        try (java.sql.Connection c = dataSource.getConnection()) {
            try (java.sql.Statement s = c.createStatement()) {
                for (String sql : sqls) { n += s.executeUpdate(sql); }
            }
        } catch (Exception e) {
            throw new BizException("重置失败：" + e.getMessage());
        }
        Map<String, Object> r = new HashMap<>();
        r.put("affectedRows", n);
        r.put("message", "演示数据已重置");
        return r;
    }

    /** 全局统计 */
    public Map<String, Object> overview() {
        requireAdmin();
        Map<String, Object> m = new HashMap<>();
        m.put("students",   userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getRole, "student")));
        m.put("teachers",   userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getRole, "teacher")));
        m.put("activities", activityMapper.selectCount(null));
        m.put("checkins",   checkinRecordMapper.selectCount(new LambdaQueryWrapper<com.labor.edu.entity.CheckinRecord>()
                .eq(com.labor.edu.entity.CheckinRecord::getStatus, "success")));
        m.put("submissions", submissionMapper.selectCount(null));
        m.put("pending",    submissionMapper.selectCount(new LambdaQueryWrapper<com.labor.edu.entity.Submission>()
                .eq(com.labor.edu.entity.Submission::getStatus, "pending")));
        return m;
    }
}
