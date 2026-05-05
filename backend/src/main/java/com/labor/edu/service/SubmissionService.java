package com.labor.edu.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.labor.edu.common.BizException;
import com.labor.edu.common.UserContext;
import com.labor.edu.entity.*;
import com.labor.edu.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SubmissionService {

    private final SubmissionMapper submissionMapper;
    private final ActivityMapper activityMapper;
    private final UserMapper userMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final CheckinRecordMapper checkinRecordMapper;
    private final MessageService messageService;

    private static final DateTimeFormatter MMDD = DateTimeFormatter.ofPattern("MM/dd");

    /** 学生提交成果（幂等：已有则更新） */
    public Submission submit(Long activityId, String content, List<String> imageUrls) {
        Long me = UserContext.requireUserId();
        if (!"student".equals(UserContext.role())) throw new BizException("仅学生");
        if (activityMapper.selectById(activityId) == null) throw new BizException("活动不存在");

        Long enrolled = enrollmentMapper.selectCount(new LambdaQueryWrapper<Enrollment>()
                .eq(Enrollment::getActivityId, activityId)
                .eq(Enrollment::getStudentId, me)
                .eq(Enrollment::getStatus, "enrolled"));
        if (enrolled == null || enrolled == 0) throw new BizException("请先报名该活动");

        Submission exist = submissionMapper.selectOne(new LambdaQueryWrapper<Submission>()
                .eq(Submission::getActivityId, activityId)
                .eq(Submission::getStudentId, me));
        String imgJson = imageUrls == null ? "[]" : JSONUtil.toJsonStr(imageUrls);
        if (exist != null) {
            if ("reviewed".equals(exist.getStatus())) throw new BizException("已评阅，不可修改");
            exist.setContent(content);
            exist.setImages(imgJson);
            exist.setSubmittedAt(LocalDateTime.now());
            submissionMapper.updateById(exist);
            return exist;
        }
        Submission s = new Submission();
        s.setActivityId(activityId);
        s.setStudentId(me);
        s.setContent(content);
        s.setImages(imgJson);
        s.setStatus("pending");
        s.setSubmittedAt(LocalDateTime.now());
        submissionMapper.insert(s);
        return s;
    }

    /** 学生查看自己在某活动的提交 */
    public Submission myByActivity(Long activityId) {
        Long me = UserContext.requireUserId();
        return submissionMapper.selectOne(new LambdaQueryWrapper<Submission>()
                .eq(Submission::getActivityId, activityId)
                .eq(Submission::getStudentId, me));
    }

    /** 教师：待评阅列表（含学生姓名、活动名、提交时间） */
    public List<Map<String, Object>> pendingReviews(Integer limit) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        LambdaQueryWrapper<Submission> w = new LambdaQueryWrapper<Submission>()
                .eq(Submission::getStatus, "pending")
                .orderByDesc(Submission::getSubmittedAt);
        if (limit != null && limit > 0) w.last("limit " + limit);
        return enrich(submissionMapper.selectList(w));
    }

    /** 教师：某活动的全部成果（按 submittedAt desc） */
    public List<Map<String, Object>> byActivity(Long activityId) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        return enrich(submissionMapper.selectList(new LambdaQueryWrapper<Submission>()
                .eq(Submission::getActivityId, activityId)
                .orderByDesc(Submission::getSubmittedAt)));
    }

    /** 教师评阅：打分 + 评语 → 学时加权计入学生累计 */
    @Transactional
    public Submission review(Long submissionId, Integer score, String comment) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        if (score == null || score < 0 || score > 100) throw new BizException("分数应为 0-100");
        Submission s = submissionMapper.selectById(submissionId);
        if (s == null) throw new BizException("成果不存在");
        boolean alreadyCounted = "reviewed".equals(s.getStatus());

        s.setScore(score);
        s.setComment(comment);
        s.setStatus("reviewed");
        s.setReviewedBy(UserContext.requireUserId());
        s.setReviewedAt(LocalDateTime.now());
        submissionMapper.updateById(s);

        if (!alreadyCounted) {
            addStudentHours(s.getStudentId(), s.getActivityId(), score);
        }

        Activity a = activityMapper.selectById(s.getActivityId());
        String title = a == null ? "成果" : a.getTitle();
        messageService.send(s.getStudentId(), "review",
                "成果已获评阅：" + title,
                "得分 " + score + " 分；评语：" + (comment == null ? "—" : comment),
                s.getId());
        return s;
    }

    /** 学生学时记录列表（首页/我的页用） */
    public List<Map<String, Object>> myRecords() {
        Long me = UserContext.requireUserId();
        // 以签到成功 + 已评阅的 submission 作为认定依据；仅有签到视为"待评阅"
        List<CheckinRecord> checkins = checkinRecordMapper.selectList(
                new LambdaQueryWrapper<CheckinRecord>()
                        .eq(CheckinRecord::getStudentId, me)
                        .eq(CheckinRecord::getStatus, "success")
                        .orderByDesc(CheckinRecord::getCheckinAt));
        if (checkins.isEmpty()) return Collections.emptyList();
        Set<Long> aIds = checkins.stream().map(CheckinRecord::getActivityId).collect(Collectors.toSet());
        Map<Long, Activity> aMap = activityMapper.selectBatchIds(aIds).stream()
                .collect(Collectors.toMap(Activity::getId, a -> a));
        Map<Long, Submission> sMap = submissionMapper.selectList(new LambdaQueryWrapper<Submission>()
                        .eq(Submission::getStudentId, me)
                        .in(Submission::getActivityId, aIds))
                .stream().collect(Collectors.toMap(Submission::getActivityId, s -> s));

        List<Map<String, Object>> out = new ArrayList<>();
        for (CheckinRecord c : checkins) {
            Activity a = aMap.get(c.getActivityId());
            if (a == null) continue;
            Submission sub = sMap.get(c.getActivityId());
            Map<String, Object> r = new HashMap<>();
            r.put("id", c.getId());
            r.put("activityId", a.getId());
            r.put("date", c.getCheckinAt().format(MMDD));
            r.put("title", a.getTitle());
            r.put("hours", a.getHours());
            r.put("category", a.getCategory());
            r.put("status", sub != null && "reviewed".equals(sub.getStatus()) ? "已认定" : "待评阅");
            r.put("score", sub == null ? null : sub.getScore());
            out.add(r);
        }
        return out;
    }

    /** 教师：某活动的考勤名单（合并报名 + 签到 + 提交 + 评阅） */
    public List<Map<String, Object>> attendance(Long activityId) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        List<Enrollment> enrolls = enrollmentMapper.selectList(new LambdaQueryWrapper<Enrollment>()
                .eq(Enrollment::getActivityId, activityId)
                .eq(Enrollment::getStatus, "enrolled"));
        if (enrolls.isEmpty()) return Collections.emptyList();
        List<Long> studentIds = enrolls.stream().map(Enrollment::getStudentId).collect(Collectors.toList());
        Map<Long, User> users = userMapper.selectBatchIds(studentIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        Map<Long, CheckinRecord> ck = checkinRecordMapper.selectList(new LambdaQueryWrapper<CheckinRecord>()
                        .eq(CheckinRecord::getActivityId, activityId)
                        .eq(CheckinRecord::getStatus, "success")
                        .in(CheckinRecord::getStudentId, studentIds))
                .stream().collect(Collectors.toMap(CheckinRecord::getStudentId, x -> x));
        Map<Long, Submission> subs = submissionMapper.selectList(new LambdaQueryWrapper<Submission>()
                        .eq(Submission::getActivityId, activityId)
                        .in(Submission::getStudentId, studentIds))
                .stream().collect(Collectors.toMap(Submission::getStudentId, x -> x));

        DateTimeFormatter HHmm = DateTimeFormatter.ofPattern("HH:mm");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Long sid : studentIds) {
            User u = users.get(sid);
            Map<String, Object> row = new HashMap<>();
            row.put("studentId", sid);
            row.put("name", u == null ? "" : u.getName());
            row.put("no", u == null ? "" : u.getStudentNo());
            CheckinRecord c = ck.get(sid);
            if (c != null) {
                row.put("status", "已签到");
                row.put("time", c.getCheckinAt().format(HHmm));
            } else {
                row.put("status", "未签到");
                row.put("time", "—");
            }
            Submission s = subs.get(sid);
            row.put("submitted", s != null);
            row.put("reviewed", s != null && "reviewed".equals(s.getStatus()));
            row.put("score", s == null ? null : s.getScore());
            out.add(row);
        }
        return out;
    }

    /** 学时加权：new_total = old + base_hours × quality_factor × score/100 */
    private void addStudentHours(Long studentId, Long activityId, int score) {
        User u = userMapper.selectById(studentId);
        Activity a = activityMapper.selectById(activityId);
        if (u == null || a == null) return;
        BigDecimal baseHours = a.getHours() == null ? BigDecimal.ZERO : a.getHours();
        BigDecimal q = a.getQualityFactor() == null ? BigDecimal.ONE : a.getQualityFactor();
        BigDecimal scoreFactor = BigDecimal.valueOf(score).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal gained = baseHours.multiply(q).multiply(scoreFactor).setScale(1, RoundingMode.HALF_UP);
        BigDecimal newTotal = (u.getTotalHours() == null ? BigDecimal.ZERO : u.getTotalHours()).add(gained);
        u.setTotalHours(newTotal);
        userMapper.updateById(u);
    }

    private List<Map<String, Object>> enrich(List<Submission> list) {
        if (list.isEmpty()) return Collections.emptyList();
        Set<Long> aIds = list.stream().map(Submission::getActivityId).collect(Collectors.toSet());
        Set<Long> sIds = list.stream().map(Submission::getStudentId).collect(Collectors.toSet());
        Map<Long, Activity> aMap = activityMapper.selectBatchIds(aIds).stream()
                .collect(Collectors.toMap(Activity::getId, a -> a));
        Map<Long, User> uMap = userMapper.selectBatchIds(sIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        DateTimeFormatter MMDD_ = DateTimeFormatter.ofPattern("MM/dd");
        return list.stream().map(s -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", s.getId());
            m.put("activityId", s.getActivityId());
            m.put("studentId", s.getStudentId());
            User u = uMap.get(s.getStudentId());
            m.put("name", u == null ? "" : u.getName());
            m.put("no", u == null ? "" : u.getStudentNo());
            Activity a = aMap.get(s.getActivityId());
            m.put("activity", a == null ? "" : a.getTitle());
            m.put("hours", a == null ? null : a.getHours());
            m.put("date", s.getSubmittedAt() == null ? "" : s.getSubmittedAt().format(MMDD_));
            m.put("content", s.getContent());
            m.put("images", s.getImages() == null ? "[]" : s.getImages());
            m.put("score", s.getScore());
            m.put("comment", s.getComment());
            m.put("status", s.getStatus());
            return m;
        }).collect(Collectors.toList());
    }
}
