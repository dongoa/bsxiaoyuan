package com.labor.edu.filter;

import com.labor.edu.common.BizException;
import com.labor.edu.common.UserContext;
import com.labor.edu.util.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) {
        String token = req.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        if (token == null || token.isEmpty()) {
            throw new BizException(401, "未登录");
        }
        try {
            Claims c = jwtUtil.parse(token);
            Long userId = Long.parseLong(c.getSubject());
            String role = c.get("role", String.class);
            UserContext.set(userId, role);
        } catch (Exception e) {
            throw new BizException(401, "token 无效或已过期");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp, Object handler, Exception ex) {
        UserContext.clear();
    }
}
