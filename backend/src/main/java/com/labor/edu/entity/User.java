package com.labor.edu.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("`user`")
public class User {
    private Long id;
    private String openid;
    private String username;
    private String password;
    private String role;          // student / teacher / admin
    private String name;
    private String studentNo;
    private String className;
    private String college;
    private String phone;
    private String avatar;
    private BigDecimal totalHours;
    private BigDecimal requiredHours;
    private LocalDateTime createdAt;
}
