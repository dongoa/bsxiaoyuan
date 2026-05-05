package com.labor.edu.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("enrollment")
public class Enrollment {
    private Long id;
    private Long activityId;
    private Long studentId;
    private String status;    // enrolled / cancelled
    private LocalDateTime enrolledAt;
}
