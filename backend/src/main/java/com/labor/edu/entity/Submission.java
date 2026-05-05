package com.labor.edu.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("submission")
public class Submission {
    private Long id;
    private Long activityId;
    private Long studentId;
    private String content;
    private String images;          // JSON array of URL strings
    private LocalDateTime submittedAt;
    private Integer score;
    private String comment;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private String status;          // pending / reviewed
}
