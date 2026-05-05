package com.labor.edu.controller;

import com.labor.edu.common.R;
import com.labor.edu.entity.User;
import com.labor.edu.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/users")
    public R<List<User>> users(@RequestParam(required = false) String role,
                                @RequestParam(required = false) String keyword) {
        return R.ok(adminService.listUsers(role, keyword));
    }

    @PostMapping("/users")
    public R<User> create(@RequestBody User body) { return R.ok(adminService.createUser(body)); }

    @PostMapping("/users/batch-import")
    public R<Map<String, Object>> batchImport(@RequestBody Map<String, String> body) {
        return R.ok(adminService.batchImport(body.get("csv")));
    }

    @DeleteMapping("/users/{id}")
    public R<Boolean> deleteUser(@PathVariable Long id) {
        return R.ok(adminService.deleteUser(id));
    }

    @GetMapping("/overview")
    public R<Map<String, Object>> overview() { return R.ok(adminService.overview()); }

    @GetMapping("/permissions")
    public R<Map<String, Object>> permissions() { return R.ok(adminService.permissionMatrix()); }

    @GetMapping("/system-info")
    public R<Map<String, Object>> systemInfo() { return R.ok(adminService.systemInfo()); }

    @PostMapping("/reset-demo")
    public R<Map<String, Object>> resetDemo() { return R.ok(adminService.resetDemoData()); }
}
