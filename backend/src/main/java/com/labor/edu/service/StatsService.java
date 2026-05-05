package com.labor.edu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.labor.edu.common.BizException;
import com.labor.edu.common.UserContext;
import com.labor.edu.entity.*;
import com.labor.edu.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final UserMapper userMapper;
    private final ActivityMapper activityMapper;
    private final CheckinRecordMapper checkinRecordMapper;
    private final SubmissionMapper submissionMapper;

    private static final String[] CAT_COLORS = {
            "#2d7a4f", "#5aa77a", "#d68b3c", "#c4a8d8", "#e8d680"
    };

    /**
     * 学生：分类学时占比。
     * B7 修复：以前只算"已评阅 submission"，导致绝大多数情况只显示 1 个分类。
     * 改为：以"已成功签到"为准 (×0.7 折算未评阅)；评阅过则用真实加权学时。
     */
    public List<Map<String, Object>> myCategoryBreakdown() {
        Long me = UserContext.requireUserId();
        List<CheckinRecord> checkins = checkinRecordMapper.selectList(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getStudentId, me)
                .eq(CheckinRecord::getStatus, "success"));
        if (checkins.isEmpty()) return emptyCategories();

        Set<Long> aIds = checkins.stream().map(CheckinRecord::getActivityId).collect(Collectors.toSet());
        Map<Long, Activity> aMap = activityMapper.selectBatchIds(aIds).stream()
                .collect(Collectors.toMap(Activity::getId, a -> a));
        Map<Long, Submission> sMap = submissionMapper.selectList(new LambdaQueryWrapper<Submission>()
                        .eq(Submission::getStudentId, me)
                        .in(Submission::getActivityId, aIds))
                .stream().collect(Collectors.toMap(Submission::getActivityId, s -> s));

        Map<String, BigDecimal> byCat = new LinkedHashMap<>();
        for (CheckinRecord c : checkins) {
            Activity a = aMap.get(c.getActivityId());
            if (a == null || a.getHours() == null) continue;
            Submission sub = sMap.get(c.getActivityId());
            BigDecimal gained;
            if (sub != null && "reviewed".equals(sub.getStatus()) && sub.getScore() != null) {
                gained = a.getHours()
                        .multiply(a.getQualityFactor() == null ? BigDecimal.ONE : a.getQualityFactor())
                        .multiply(BigDecimal.valueOf(sub.getScore()).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP));
            } else {
                // 已签到但未评阅 → 暂记 70%
                gained = a.getHours().multiply(new BigDecimal("0.7"));
            }
            byCat.merge(a.getCategory() == null ? "其他" : a.getCategory(), gained, BigDecimal::add);
        }
        return toCategoryView(byCat);
    }

    /** 全局分类分布（教师端数据看板用） */
    public List<Map<String, Object>> categoryDistribution() {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        List<Activity> activities = activityMapper.selectList(null);
        Map<String, BigDecimal> byCat = new LinkedHashMap<>();
        // 按"成功签到次数 × 活动学时"统计该分类总学时
        List<CheckinRecord> all = checkinRecordMapper.selectList(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getStatus, "success"));
        Map<Long, Activity> aMap = activities.stream()
                .collect(Collectors.toMap(Activity::getId, a -> a));
        for (CheckinRecord c : all) {
            Activity a = aMap.get(c.getActivityId());
            if (a == null || a.getHours() == null) continue;
            byCat.merge(a.getCategory() == null ? "其他" : a.getCategory(), a.getHours(), BigDecimal::add);
        }
        return toCategoryView(byCat);
    }

    private List<Map<String, Object>> toCategoryView(Map<String, BigDecimal> byCat) {
        List<Map<String, Object>> out = new ArrayList<>();
        int i = 0;
        for (Map.Entry<String, BigDecimal> e : byCat.entrySet()) {
            Map<String, Object> m = new HashMap<>();
            m.put("color", CAT_COLORS[i % CAT_COLORS.length]);
            m.put("k", e.getKey());
            BigDecimal v = e.getValue().setScale(1, java.math.RoundingMode.HALF_UP);
            m.put("v", v + "h");
            m.put("hours", v);
            out.add(m);
            i++;
        }
        return out.isEmpty() ? emptyCategories() : out;
    }

    private List<Map<String, Object>> emptyCategories() {
        List<Map<String, Object>> list = new ArrayList<>();
        String[] keys = {"校园服务", "社会服务", "专业劳动", "文化服务", "生活劳动"};
        for (int i = 0; i < keys.length; i++) {
            Map<String, Object> m = new HashMap<>();
            m.put("k", keys[i]); m.put("v", "0h"); m.put("hours", BigDecimal.ZERO);
            m.put("color", CAT_COLORS[i % CAT_COLORS.length]);
            list.add(m);
        }
        return list;
    }

    /** 教师端：工作台数据 */
    public Map<String, Object> teacherDashboard() {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        Long me = UserContext.requireUserId();
        LambdaQueryWrapper<Activity> actW = new LambdaQueryWrapper<>();
        if (!UserContext.isAdmin()) actW.eq(Activity::getCreatedBy, me);
        List<Activity> myActs = activityMapper.selectList(actW);
        List<Long> myActIds = myActs.stream().map(Activity::getId).collect(Collectors.toList());

        // B13：dashboard 数字必须和"成果评阅"页一致——后者查全局待评阅，这里也查全局
        Long pendingCount = submissionMapper.selectCount(new LambdaQueryWrapper<Submission>()
                .eq(Submission::getStatus, "pending"));

        // 教师自己发布的活动累计签到
        Long totalCheckins = myActIds.isEmpty() ? 0L :
                checkinRecordMapper.selectCount(new LambdaQueryWrapper<CheckinRecord>()
                        .in(CheckinRecord::getActivityId, myActIds)
                        .eq(CheckinRecord::getStatus, "success"));

        // 累计学时（从评阅过的成果聚合）
        BigDecimal totalHours = BigDecimal.ZERO;
        if (!myActIds.isEmpty()) {
            List<Submission> reviewed = submissionMapper.selectList(new LambdaQueryWrapper<Submission>()
                    .in(Submission::getActivityId, myActIds)
                    .eq(Submission::getStatus, "reviewed"));
            Map<Long, Activity> aMap = myActs.stream()
                    .collect(Collectors.toMap(Activity::getId, a -> a));
            for (Submission s : reviewed) {
                Activity a = aMap.get(s.getActivityId());
                if (a == null || a.getHours() == null || s.getScore() == null) continue;
                totalHours = totalHours.add(a.getHours()
                        .multiply(BigDecimal.valueOf(s.getScore())
                                .divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP)));
            }
        }

        long ongoing = myActs.stream().filter(a -> "ongoing".equals(a.getStatus()) || "open".equals(a.getStatus())).count();

        Map<String, Object> m = new HashMap<>();
        m.put("activities", myActs.size());
        m.put("ongoing", ongoing);
        m.put("pendingReviews", pendingCount);
        m.put("totalCheckins", totalCheckins);
        m.put("totalHours", totalHours.setScale(1, java.math.RoundingMode.HALF_UP));

        // 一周签到趋势（最近 7 天）
        List<Map<String, Object>> weekly = new ArrayList<>();
        String[] labels = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            long dayCount = myActIds.isEmpty() ? 0 :
                    checkinRecordMapper.selectCount(new LambdaQueryWrapper<CheckinRecord>()
                            .in(CheckinRecord::getActivityId, myActIds)
                            .eq(CheckinRecord::getStatus, "success")
                            .ge(CheckinRecord::getCheckinAt, d.atStartOfDay())
                            .lt(CheckinRecord::getCheckinAt, d.plusDays(1).atStartOfDay()));
            Map<String, Object> day = new HashMap<>();
            day.put("d", labels[(d.getDayOfWeek().getValue() - 1) % 7]);
            day.put("v", dayCount);
            weekly.add(day);
        }
        m.put("weekly", weekly);

        return m;
    }

    /** B15：学生维度统计——每个学生的活动数 / 累计学时 / 已评阅次数 */
    public List<Map<String, Object>> studentStats(String keyword) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        LambdaQueryWrapper<User> w = new LambdaQueryWrapper<User>().eq(User::getRole, "student");
        if (keyword != null && !keyword.isEmpty()) {
            w.and(x -> x.like(User::getName, keyword)
                    .or().like(User::getStudentNo, keyword)
                    .or().like(User::getClassName, keyword));
        }
        List<User> students = userMapper.selectList(w);
        List<Map<String, Object>> out = new ArrayList<>();
        for (User u : students) {
            Long checkins = checkinRecordMapper.selectCount(new LambdaQueryWrapper<CheckinRecord>()
                    .eq(CheckinRecord::getStudentId, u.getId())
                    .eq(CheckinRecord::getStatus, "success"));
            Long reviewed = submissionMapper.selectCount(new LambdaQueryWrapper<Submission>()
                    .eq(Submission::getStudentId, u.getId())
                    .eq(Submission::getStatus, "reviewed"));
            Long pending = submissionMapper.selectCount(new LambdaQueryWrapper<Submission>()
                    .eq(Submission::getStudentId, u.getId())
                    .eq(Submission::getStatus, "pending"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("name", u.getName());
            m.put("studentNo", u.getStudentNo());
            m.put("className", u.getClassName());
            m.put("activities", checkins);
            m.put("totalHours", u.getTotalHours());
            m.put("requiredHours", u.getRequiredHours());
            m.put("reviewed", reviewed);
            m.put("pending", pending);
            out.add(m);
        }
        // 按累计学时倒序
        out.sort((a, b) -> {
            BigDecimal ha = (BigDecimal) a.getOrDefault("totalHours", BigDecimal.ZERO);
            BigDecimal hb = (BigDecimal) b.getOrDefault("totalHours", BigDecimal.ZERO);
            return hb.compareTo(ha);
        });
        return out;
    }

    /** 学院排行（简化：按学院汇总学时） */
    public List<Map<String, Object>> collegeRank() {
        List<User> students = userMapper.selectList(new LambdaQueryWrapper<User>().eq(User::getRole, "student"));
        Map<String, BigDecimal> byCollege = new HashMap<>();
        Map<String, Integer> cntByCollege = new HashMap<>();
        for (User u : students) {
            String c = u.getCollege() == null ? "其他" : u.getCollege();
            byCollege.merge(c, u.getTotalHours() == null ? BigDecimal.ZERO : u.getTotalHours(), BigDecimal::add);
            cntByCollege.merge(c, 1, Integer::sum);
        }
        BigDecimal max = byCollege.values().stream().max(BigDecimal::compareTo).orElse(BigDecimal.ONE);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : byCollege.entrySet()) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", e.getKey());
            m.put("hours", e.getValue());
            int progress = max.compareTo(BigDecimal.ZERO) > 0
                    ? e.getValue().multiply(BigDecimal.valueOf(100)).divide(max, 0, java.math.RoundingMode.HALF_UP).intValue()
                    : 0;
            m.put("progress", progress);
            out.add(m);
        }
        out.sort((a, b) -> ((BigDecimal) b.get("hours")).compareTo((BigDecimal) a.get("hours")));
        return out;
    }
}
