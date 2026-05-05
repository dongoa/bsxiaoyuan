package com.labor.edu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.labor.edu.common.BizException;
import com.labor.edu.common.UserContext;
import com.labor.edu.entity.*;
import com.labor.edu.mapper.*;
import com.labor.edu.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CheckinService {

    private final ActivityMapper activityMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final QrCodeMapper qrCodeMapper;
    private final CheckinRecordMapper checkinRecordMapper;

    /** 教师/管理员生成活动二维码（若存在复用） */
    public QrCode ensureQrCode(Long activityId) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        Activity a = activityMapper.selectById(activityId);
        if (a == null) throw new BizException("活动不存在");
        QrCode exist = qrCodeMapper.selectOne(new LambdaQueryWrapper<QrCode>().eq(QrCode::getActivityId, activityId));
        if (exist != null) return exist;
        QrCode q = new QrCode();
        q.setActivityId(activityId);
        q.setCode("qr-act-" + activityId + "-" + UUID.randomUUID().toString().substring(0, 8));
        q.setValidFrom(a.getStartTime().minusMinutes(30));
        q.setValidTo(a.getEndTime().plusMinutes(30));
        qrCodeMapper.insert(q);
        return q;
    }

    /** B17：教师手动刷新活动码（生成新 code，旧 code 失效） */
    public QrCode refreshQrCode(Long activityId) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        Activity a = activityMapper.selectById(activityId);
        if (a == null) throw new BizException("活动不存在");
        QrCode exist = qrCodeMapper.selectOne(new LambdaQueryWrapper<QrCode>().eq(QrCode::getActivityId, activityId));
        if (exist != null) qrCodeMapper.deleteById(exist.getId());
        return ensureQrCode(activityId);
    }

    /**
     * 学生签到：扫码 code + 当前经纬度 + 设备 id。
     * 流程：qrCode 有效性 → 时间窗口 → 已报名 → Haversine 判围栏 → 防重复。
     */
    public Map<String, Object> checkin(String code, Double lat, Double lng, String deviceId) {
        Long me = UserContext.requireUserId();
        if (!"student".equals(UserContext.role())) throw new BizException("仅学生可签到");
        if (code == null || code.isEmpty()) throw new BizException("二维码无效");

        QrCode q = qrCodeMapper.selectOne(new LambdaQueryWrapper<QrCode>().eq(QrCode::getCode, code));
        if (q == null) throw new BizException("二维码无效或已失效");

        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(q.getValidFrom())) {
            recordFail(q.getActivityId(), me, lat, lng, null, deviceId, "未到签到时间");
            throw new BizException("未到签到时间（" + q.getValidFrom() + " 开始）");
        }
        if (now.isAfter(q.getValidTo())) {
            recordFail(q.getActivityId(), me, lat, lng, null, deviceId, "签到时间已过");
            throw new BizException("签到时间已过");
        }

        Activity a = activityMapper.selectById(q.getActivityId());
        if (a == null) throw new BizException("活动不存在");

        // 必须已报名
        Long enrolled = enrollmentMapper.selectCount(new LambdaQueryWrapper<Enrollment>()
                .eq(Enrollment::getActivityId, a.getId())
                .eq(Enrollment::getStudentId, me)
                .eq(Enrollment::getStatus, "enrolled"));
        if (enrolled == null || enrolled == 0) {
            recordFail(a.getId(), me, lat, lng, null, deviceId, "未报名该活动");
            throw new BizException("您尚未报名该活动，请先报名");
        }

        // 防重复：已成功签到过 → 直接返回原记录
        CheckinRecord prev = checkinRecordMapper.selectOne(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getActivityId, a.getId())
                .eq(CheckinRecord::getStudentId, me)
                .eq(CheckinRecord::getStatus, "success")
                .last("limit 1"));
        if (prev != null) {
            return buildResp(a, prev, true);
        }

        // 距离判定（B17：定位失败时允许签到但记录 distance=null）
        Integer distance = null;
        int radius = a.getGeoRadius() == null ? 100 : a.getGeoRadius();
        if (lat != null && lng != null && a.getLocationLat() != null && a.getLocationLng() != null) {
            distance = (int) Math.round(GeoUtil.distance(
                    lat, lng,
                    a.getLocationLat().doubleValue(),
                    a.getLocationLng().doubleValue()));
            if (distance > radius) {
                recordFail(a.getId(), me, lat, lng, distance, deviceId, "不在活动范围内：" + distance + "m");
                throw new BizException("您距离活动地点 " + distance + " 米，超出围栏（" + radius + "m）");
            }
        }
        // 没传坐标 / 活动无坐标 → 跳过围栏校验，distance=null 表示"位置未知但允许"

        CheckinRecord r = new CheckinRecord();
        r.setActivityId(a.getId());
        r.setStudentId(me);
        r.setMethod("scan");
        if (lat != null) r.setLat(BigDecimal.valueOf(lat));
        if (lng != null) r.setLng(BigDecimal.valueOf(lng));
        r.setDistance(distance);
        r.setDeviceId(deviceId);
        r.setStatus("success");
        r.setCheckinAt(now);
        checkinRecordMapper.insert(r);

        return buildResp(a, r, false);
    }

    /** 某学生某活动的签到状态 */
    public Map<String, Object> myStatus(Long activityId) {
        Long me = UserContext.requireUserId();
        CheckinRecord r = checkinRecordMapper.selectOne(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getActivityId, activityId)
                .eq(CheckinRecord::getStudentId, me)
                .eq(CheckinRecord::getStatus, "success")
                .last("limit 1"));
        Map<String, Object> m = new HashMap<>();
        m.put("checkedIn", r != null);
        m.put("record", r);
        return m;
    }

    /** 教师：某活动的签到花名册 */
    public List<Map<String, Object>> roster(Long activityId) {
        if (!UserContext.isTeacher()) throw new BizException(403, "仅教师/管理员");
        List<Enrollment> enrolls = enrollmentMapper.selectList(new LambdaQueryWrapper<Enrollment>()
                .eq(Enrollment::getActivityId, activityId)
                .eq(Enrollment::getStatus, "enrolled"));
        if (enrolls.isEmpty()) return Collections.emptyList();
        List<Long> studentIds = enrolls.stream().map(Enrollment::getStudentId).collect(Collectors.toList());
        List<CheckinRecord> checkins = checkinRecordMapper.selectList(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getActivityId, activityId)
                .eq(CheckinRecord::getStatus, "success")
                .in(CheckinRecord::getStudentId, studentIds));
        Map<Long, CheckinRecord> byStudent = checkins.stream()
                .collect(Collectors.toMap(CheckinRecord::getStudentId, x -> x));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Long sid : studentIds) {
            Map<String, Object> row = new HashMap<>();
            row.put("studentId", sid);
            CheckinRecord r = byStudent.get(sid);
            row.put("checkedIn", r != null);
            row.put("record", r);
            result.add(row);
        }
        return result;
    }

    private void recordFail(Long activityId, Long me, Double lat, Double lng, Integer distance, String deviceId, String reason) {
        CheckinRecord r = new CheckinRecord();
        r.setActivityId(activityId);
        r.setStudentId(me);
        r.setMethod("scan");
        if (lat != null) r.setLat(BigDecimal.valueOf(lat));
        if (lng != null) r.setLng(BigDecimal.valueOf(lng));
        r.setDistance(distance);
        r.setDeviceId(deviceId);
        r.setStatus("failed");
        r.setFailReason(reason);
        r.setCheckinAt(LocalDateTime.now());
        try { checkinRecordMapper.insert(r); } catch (Exception e) { log.warn("failed to log fail", e); }
    }

    private Map<String, Object> buildResp(Activity a, CheckinRecord r, boolean repeated) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("repeated", repeated);
        resp.put("activityId", a.getId());
        resp.put("activityTitle", a.getTitle());
        resp.put("location", a.getLocationName());
        resp.put("checkinAt", r.getCheckinAt());
        resp.put("distance", r.getDistance());
        resp.put("hours", a.getHours());
        return resp;
    }
}
