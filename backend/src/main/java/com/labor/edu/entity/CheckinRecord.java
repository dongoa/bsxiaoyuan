package com.labor.edu.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("checkin_record")
public class CheckinRecord {
    private Long id;
    private Long activityId;
    private Long studentId;
    private LocalDateTime checkinAt;
    private String method;         // scan / manual
    private BigDecimal lat;
    private BigDecimal lng;
    private Integer distance;
    private String deviceId;
    private String status;         // success / failed
    private String failReason;
}
