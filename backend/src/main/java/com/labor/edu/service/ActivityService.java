package com.labor.edu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.labor.edu.common.BizException;
import com.labor.edu.common.UserContext;
import com.labor.edu.dto.ActivityVO;
import com.labor.edu.entity.Activity;
import com.labor.edu.entity.Enrollment;
import com.labor.edu.entity.User;
import com.labor.edu.mapper.ActivityMapper;
import com.labor.edu.mapper.EnrollmentMapper;
import com.labor.edu.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ActivityService {

    private final ActivityMapper activityMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final UserMapper userMapper;
    private final MessageService messageService;

    /** 活动列表：可按 category / status 过滤，按开始时间倒序 */
    public List<ActivityVO> list(String category, String status) {
        LambdaQueryWrapper<Activity> w = new LambdaQueryWrapper<>();
        if (category != null && !category.isEmpty() && !"全部".equals(category)) {
            w.eq(Activity::getCategory, category);
        }
        if (status != null && !status.isEmpty()) {
            w.eq(Activity::getStatus, status);
        }
        w.orderByDesc(Activity::getStartTime);
        List<Activity> activities = activityMapper.selectList(w);
        return enrich(activities);
    }

    /** 首页推荐：最近 2 条 open/ongoing */
    public List<ActivityVO> recommended() {
        LambdaQueryWrapper<Activity> w = new LambdaQueryWrapper<>();
        w.in(Activity::getStatus, Arrays.asList("open", "ongoing"))
         .orderByDesc(Activity::getStartTime)
         .last("limit 3");
        return enrich(activityMapper.selectList(w));
    }

    public ActivityVO detail(Long id) {
        Activity a = activityMapper.selectById(id);
        if (a == null) throw new BizException("活动不存在");
        User t = a.getCreatedBy() == null ? null : userMapper.selectById(a.getCreatedBy());
        Boolean enrolled = null;
        Long me = UserContext.userId();
        if (me != null && "student".equals(UserContext.role())) {
            Long cnt = enrollmentMapper.selectCount(new LambdaQueryWrapper<Enrollment>()
                    .eq(Enrollment::getActivityId, id)
                    .eq(Enrollment::getStudentId, me)
                    .eq(Enrollment::getStatus, "enrolled"));
            enrolled = cnt != null && cnt > 0;
        }
        return ActivityVO.of(a, t, enrolled);
    }

    /** 教师/管理员发布活动 */
    public Activity create(Activity a) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员可发布");
        a.setId(null);
        a.setCreatedBy(UserContext.requireUserId());
        if (a.getStatus() == null) a.setStatus("open");
        if (a.getEnrolledCount() == null) a.setEnrolledCount(0);
        if (a.getGeoRadius() == null) a.setGeoRadius(100);
        activityMapper.insert(a);
        return a;
    }

    /** B1：教师编辑自己的活动；管理员可编辑任意 */
    public Activity update(Long id, Activity body) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        Activity a = activityMapper.selectById(id);
        if (a == null) throw new BizException("活动不存在");
        if (!UserContext.isAdmin() && !UserContext.requireUserId().equals(a.getCreatedBy())) {
            throw new BizException(403, "只能编辑自己发布的活动");
        }
        // 覆盖允许修改的字段；不允许改 id / createdBy / enrolledCount
        if (body.getTitle() != null) a.setTitle(body.getTitle());
        if (body.getCategory() != null) a.setCategory(body.getCategory());
        if (body.getDescription() != null) a.setDescription(body.getDescription());
        if (body.getCoverImage() != null) a.setCoverImage(body.getCoverImage());
        if (body.getLocationName() != null) a.setLocationName(body.getLocationName());
        if (body.getLocationLat() != null) a.setLocationLat(body.getLocationLat());
        if (body.getLocationLng() != null) a.setLocationLng(body.getLocationLng());
        if (body.getGeoRadius() != null) a.setGeoRadius(body.getGeoRadius());
        if (body.getStartTime() != null) a.setStartTime(body.getStartTime());
        if (body.getEndTime() != null) a.setEndTime(body.getEndTime());
        if (body.getHours() != null) a.setHours(body.getHours());
        if (body.getQuota() != null) a.setQuota(body.getQuota());
        if (body.getStatus() != null) a.setStatus(body.getStatus());
        activityMapper.updateById(a);
        return a;
    }

    /** B4：教师手动结束活动（强制 status=closed） */
    public Activity close(Long id) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        Activity a = activityMapper.selectById(id);
        if (a == null) throw new BizException("活动不存在");
        if (!UserContext.isAdmin() && !UserContext.requireUserId().equals(a.getCreatedBy())) {
            throw new BizException(403, "只能操作自己发布的活动");
        }
        a.setStatus("closed");
        activityMapper.updateById(a);
        return a;
    }

    /** B1：教师删除/取消自己的活动 */
    public void delete(Long id) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        Activity a = activityMapper.selectById(id);
        if (a == null) throw new BizException("活动不存在");
        if (!UserContext.isAdmin() && !UserContext.requireUserId().equals(a.getCreatedBy())) {
            throw new BizException(403, "只能取消自己发布的活动");
        }
        activityMapper.deleteById(id);
    }

    /** 教师发布的我的活动 */
    public List<ActivityVO> myTeaching() {
        if (!UserContext.isTeacher()) throw new BizException(403, "非教师");
        LambdaQueryWrapper<Activity> w = new LambdaQueryWrapper<>();
        if (!UserContext.isAdmin()) {
            w.eq(Activity::getCreatedBy, UserContext.requireUserId());
        }
        w.orderByDesc(Activity::getStartTime);
        return enrich(activityMapper.selectList(w));
    }

    /** 学生报名 */
    public void enroll(Long activityId) {
        Long me = UserContext.requireUserId();
        if (!"student".equals(UserContext.role())) throw new BizException("仅学生可报名");
        Activity a = activityMapper.selectById(activityId);
        if (a == null) throw new BizException("活动不存在");
        if ("closed".equals(a.getStatus())) throw new BizException("活动已结束");
        if (a.getEnrolledCount() != null && a.getQuota() != null && a.getEnrolledCount() >= a.getQuota()) {
            throw new BizException("报名已满");
        }
        Long exists = enrollmentMapper.selectCount(new LambdaQueryWrapper<Enrollment>()
                .eq(Enrollment::getActivityId, activityId)
                .eq(Enrollment::getStudentId, me)
                .eq(Enrollment::getStatus, "enrolled"));
        if (exists != null && exists > 0) throw new BizException("已报名");

        Enrollment e = new Enrollment();
        e.setActivityId(activityId);
        e.setStudentId(me);
        e.setStatus("enrolled");
        enrollmentMapper.insert(e);

        a.setEnrolledCount((a.getEnrolledCount() == null ? 0 : a.getEnrolledCount()) + 1);
        activityMapper.updateById(a);

        messageService.send(me, "activity", "报名成功：" + a.getTitle(),
                "活动时间 " + a.getStartTime() + "，地点 " + a.getLocationName(),
                a.getId());
    }

    /** 学生已报名活动 */
    public List<ActivityVO> myEnrolled() {
        Long me = UserContext.requireUserId();
        List<Enrollment> list = enrollmentMapper.selectList(new LambdaQueryWrapper<Enrollment>()
                .eq(Enrollment::getStudentId, me)
                .eq(Enrollment::getStatus, "enrolled"));
        if (list.isEmpty()) return Collections.emptyList();
        List<Long> ids = list.stream().map(Enrollment::getActivityId).collect(Collectors.toList());
        List<Activity> activities = activityMapper.selectBatchIds(ids);
        activities.sort(Comparator.comparing(Activity::getStartTime).reversed());
        return enrich(activities);
    }

    /** 批量补齐教师信息 + 当前学生报名态 */
    private List<ActivityVO> enrich(List<Activity> activities) {
        if (activities.isEmpty()) return Collections.emptyList();
        Set<Long> teacherIds = activities.stream().map(Activity::getCreatedBy).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, User> teacherMap = teacherIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(teacherIds).stream().collect(Collectors.toMap(User::getId, u -> u));

        Set<Long> enrolledIds = Collections.emptySet();
        Long me = UserContext.userId();
        if (me != null && "student".equals(UserContext.role())) {
            List<Long> actIds = activities.stream().map(Activity::getId).collect(Collectors.toList());
            enrolledIds = enrollmentMapper.selectList(new LambdaQueryWrapper<Enrollment>()
                    .eq(Enrollment::getStudentId, me)
                    .eq(Enrollment::getStatus, "enrolled")
                    .in(Enrollment::getActivityId, actIds))
                    .stream().map(Enrollment::getActivityId).collect(Collectors.toSet());
        }
        Set<Long> finalEnrolled = enrolledIds;
        return activities.stream()
                .map(a -> ActivityVO.of(a, teacherMap.get(a.getCreatedBy()), finalEnrolled.contains(a.getId())))
                .collect(Collectors.toList());
    }
}
