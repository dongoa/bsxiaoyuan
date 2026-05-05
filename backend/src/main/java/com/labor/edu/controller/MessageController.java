package com.labor.edu.controller;

import com.labor.edu.common.R;
import com.labor.edu.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;
    private final com.labor.edu.mapper.ActivityMapper activityMapper;
    private final com.labor.edu.mapper.UserMapper userMapper;

    @GetMapping
    public R<List<Map<String, Object>>> list() { return R.ok(messageService.myList()); }

    @GetMapping("/unread-count")
    public R<Map<String, Object>> unread() {
        Map<String, Object> m = new HashMap<>();
        m.put("count", messageService.unreadCount());
        return R.ok(m);
    }

    @PostMapping("/read-all")
    public R<Void> readAll() { messageService.markAllRead(); return R.ok(); }

    @PostMapping("/{id}/read")
    public R<Void> readOne(@PathVariable Long id) { messageService.markOneRead(id); return R.ok(); }

    /** B16：学生发送咨询给活动负责教师 */
    @PostMapping("/consult")
    public R<Void> consult(@RequestBody Map<String, Object> body) {
        Long me = com.labor.edu.common.UserContext.requireUserId();
        Long activityId = Long.parseLong(body.get("activityId").toString());
        String content = (String) body.get("content");
        com.labor.edu.entity.Activity a = activityMapper.selectById(activityId);
        if (a == null) throw new com.labor.edu.common.BizException("活动不存在");
        com.labor.edu.entity.User student = userMapper.selectById(me);
        Long teacherId = a.getCreatedBy();
        if (teacherId == null) throw new com.labor.edu.common.BizException("活动无负责人");
        // 给教师发咨询消息
        messageService.send(teacherId, "consult",
                "学生咨询：" + (student == null ? "学生" : student.getName()),
                "[" + a.getTitle() + "] " + content,
                activityId);
        // 给学生自己发一条确认消息
        messageService.send(me, "system", "咨询已发送",
                "您已向 " + a.getTitle() + " 负责老师发送咨询，等待回复。", activityId);
        return R.ok();
    }
}
