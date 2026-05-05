package com.labor.edu.service;

import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.labor.edu.common.BizException;
import com.labor.edu.entity.User;
import com.labor.edu.mapper.UserMapper;
import com.labor.edu.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;

    @Value("${labor.wechat.app-id}")
    private String appId;

    @Value("${labor.wechat.app-secret}")
    private String appSecret;

    /** 微信登录：code -> openid -> user -> token */
    public Map<String, Object> wechatLogin(String code) {
        if (code == null || code.isEmpty()) throw new BizException("code 为空");
        String openid;
        if (appId == null || appId.isEmpty() || appSecret == null || appSecret.isEmpty()) {
            // 开发模式：touristappid 下 code 不可用，直接 mock
            openid = "mock_" + code;
            log.warn("[dev-mode] WeChat appId 未配置，使用 mock openid: {}", openid);
        } else {
            openid = fetchOpenId(code);
        }
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getOpenid, openid));
        if (user == null) {
            user = new User();
            user.setOpenid(openid);
            user.setRole("student");
            user.setName("新用户" + System.currentTimeMillis() % 10000);
            user.setRequiredHours(new BigDecimal("32"));
            user.setTotalHours(BigDecimal.ZERO);
            userMapper.insert(user);
        }
        return buildAuthResult(user);
    }

    /** B5：账号密码登录 */
    public Map<String, Object> passwordLogin(String username, String password) {
        if (username == null || username.isEmpty()) throw new BizException("请输入账号");
        if (password == null || password.isEmpty()) throw new BizException("请输入密码");
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (user == null) throw new BizException("账号不存在");
        if (!password.equals(user.getPassword())) throw new BizException("密码错误");
        return buildAuthResult(user);
    }

    /** B5：账号注册（仅学生角色对外开放注册）*/
    public Map<String, Object> register(String username, String password, String name, String studentNo, String className) {
        if (username == null || username.length() < 3) throw new BizException("账号至少 3 位");
        if (password == null || password.length() < 6) throw new BizException("密码至少 6 位");
        if (name == null || name.isEmpty()) throw new BizException("请填写姓名");
        Long exist = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (exist != null && exist > 0) throw new BizException("账号已存在");

        User u = new User();
        u.setUsername(username);
        u.setPassword(password);
        u.setName(name);
        u.setStudentNo(studentNo);
        u.setClassName(className);
        u.setRole("student");
        u.setCollege("智能感知与仪器学院");
        u.setOpenid("user_" + username + "_" + System.currentTimeMillis());
        u.setTotalHours(BigDecimal.ZERO);
        u.setRequiredHours(new BigDecimal("32"));
        userMapper.insert(u);
        return buildAuthResult(u);
    }

    /** 开发登录：直接按 mock openid 登录，用于演示 */
    public Map<String, Object> devLogin(String mockOpenid) {
        if (mockOpenid == null || mockOpenid.isEmpty()) mockOpenid = "mock_student_001";
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getOpenid, mockOpenid));
        if (user == null) throw new BizException("用户不存在：" + mockOpenid);
        return buildAuthResult(user);
    }

    private Map<String, Object> buildAuthResult(User user) {
        String token = jwtUtil.issue(user.getId(), user.getRole());
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("user", user);
        return result;
    }

    private String fetchOpenId(String code) {
        String url = "https://api.weixin.qq.com/sns/jscode2session";
        Map<String, Object> params = new HashMap<>();
        params.put("appid", appId);
        params.put("secret", appSecret);
        params.put("js_code", code);
        params.put("grant_type", "authorization_code");
        String resp = HttpUtil.get(url, params);
        JSONObject json = JSONUtil.parseObj(resp);
        if (json.containsKey("errcode") && json.getInt("errcode") != 0) {
            throw new BizException("微信登录失败：" + json.getStr("errmsg"));
        }
        return json.getStr("openid");
    }
}
