package com.labor.edu.common;

public class UserContext {
    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> ROLE = new ThreadLocal<>();

    public static void set(Long userId, String role) {
        USER_ID.set(userId);
        ROLE.set(role);
    }

    public static Long userId() { return USER_ID.get(); }
    public static String role() { return ROLE.get(); }
    public static boolean isTeacher() { return "teacher".equals(ROLE.get()) || "admin".equals(ROLE.get()); }
    public static boolean isAdmin() { return "admin".equals(ROLE.get()); }

    public static Long requireUserId() {
        Long id = USER_ID.get();
        if (id == null) throw new BizException(401, "未登录");
        return id;
    }

    public static void clear() {
        USER_ID.remove();
        ROLE.remove();
    }
}
