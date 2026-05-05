package com.labor.edu.dto;

import com.labor.edu.entity.Activity;
import com.labor.edu.entity.User;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 列表/详情共享的前端视图对象（字段命名贴合 wxcode mock 结构）。 */
@Data
public class ActivityVO {
    private Long id;
    private String title;
    private String org;              // 负责人/组织（教师 name）
    private String date;             // yyyy-MM-dd
    private String time;             // HH:mm – HH:mm
    private String location;
    private BigDecimal hours;
    private Integer signed;
    private Integer capacity;
    private String status;           // 报名中 / 进行中 / 已完成
    private String tone;             // brand / accent / neutral
    private String category;
    private String cover;            // keyword: greenery / books / community / canteen
    private String desc;

    // 详情页额外字段
    private BigDecimal lat;
    private BigDecimal lng;
    private Integer geoRadius;
    private Boolean enrolled;        // 当前登录学生是否已报名

    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter T = DateTimeFormatter.ofPattern("HH:mm");

    public static ActivityVO of(Activity a, User teacher, Boolean enrolled) {
        ActivityVO v = new ActivityVO();
        v.id = a.getId();
        v.title = a.getTitle();
        v.org = teacher == null ? "—" : (teacher.getName() + " · " + safeCollege(teacher));
        v.date = a.getStartTime().format(D);
        v.time = a.getStartTime().format(T) + " – " + a.getEndTime().format(T);
        v.location = a.getLocationName();
        v.hours = a.getHours();
        v.signed = a.getEnrolledCount();
        v.capacity = a.getQuota();
        // B14：按当前时间动态计算状态（draft 状态保持不变）
        String dynStatus = computeStatus(a);
        v.status = statusCn(dynStatus);
        v.tone = tone(dynStatus);
        v.category = a.getCategory();
        v.cover = a.getCoverImage();
        v.desc = a.getDescription();
        v.lat = a.getLocationLat();
        v.lng = a.getLocationLng();
        v.geoRadius = a.getGeoRadius();
        v.enrolled = enrolled;
        return v;
    }

    /** B14：按时间窗口动态计算状态。draft / closed 保持不变；其他按 now 与 start/end 关系计算。 */
    public static String computeStatus(Activity a) {
        String raw = a.getStatus();
        if ("draft".equals(raw) || "closed".equals(raw)) return raw;
        LocalDateTime now = LocalDateTime.now();
        if (a.getStartTime() != null && now.isBefore(a.getStartTime())) return "open";
        if (a.getEndTime() != null && now.isAfter(a.getEndTime())) return "closed";
        return "ongoing";
    }

    private static String safeCollege(User u) {
        return u.getCollege() == null ? "指导教师" : u.getCollege();
    }

    public static String statusCn(String s) {
        switch (s == null ? "" : s) {
            case "draft":    return "草稿";
            case "open":     return "报名中";
            case "ongoing":  return "进行中";
            case "closed":   return "已完成";
            default:         return s;
        }
    }

    public static String tone(String s) {
        switch (s == null ? "" : s) {
            case "ongoing": return "brand";
            case "open":    return "accent";
            case "closed":  return "neutral";
            default:        return "neutral";
        }
    }
}
