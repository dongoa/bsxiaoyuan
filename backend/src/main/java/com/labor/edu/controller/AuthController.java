package com.labor.edu.controller;

import com.labor.edu.common.R;
import com.labor.edu.common.UserContext;
import com.labor.edu.entity.User;
import com.labor.edu.mapper.UserMapper;
import com.labor.edu.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserMapper userMapper;

    /** 微信登录 */
    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        return R.ok(authService.wechatLogin(body.get("code")));
    }

    /** 开发登录（演示用）：mockOpenid 如 mock_student_001 / mock_teacher_001 / mock_admin_001 */
    @PostMapping("/dev-login")
    public R<Map<String, Object>> devLogin(@RequestBody Map<String, String> body) {
        return R.ok(authService.devLogin(body.get("mockOpenid")));
    }

    /** B5：账号密码登录 */
    @PostMapping("/login-password")
    public R<Map<String, Object>> loginPassword(@RequestBody Map<String, String> body) {
        return R.ok(authService.passwordLogin(body.get("username"), body.get("password")));
    }

    /** B5：注册新账号（学生）*/
    @PostMapping("/register")
    public R<Map<String, Object>> register(@RequestBody Map<String, String> body) {
        return R.ok(authService.register(
                body.get("username"), body.get("password"),
                body.get("name"), body.get("studentNo"), body.get("className")));
    }

    /** 当前登录用户 */
    @GetMapping("/me")
    public R<User> me() {
        return R.ok(userMapper.selectById(UserContext.requireUserId()));
    }
}
