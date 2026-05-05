package com.labor.edu.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("activity")
public class Activity {
    private Long id;
    private String title;
    private String category;
    private String description;
    private String coverImage;
    private String locationName;
    private BigDecimal locationLat;
    private BigDecimal locationLng;
    private Integer geoRadius;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BigDecimal hours;
    private BigDecimal qualityFactor;
    private Integer quota;
    private Integer enrolledCount;
    private String status;    // draft / open / ongoing / closed
    private Long createdBy;
    private LocalDateTime createdAt;
}
