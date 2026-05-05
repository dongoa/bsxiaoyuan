package com.labor.edu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.labor.edu.common.UserContext;
import com.labor.edu.entity.Message;
import com.labor.edu.mapper.MessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageMapper messageMapper;

    public void send(Long userId, String type, String title, String content, Long relatedId) {
        Message m = new Message();
        m.setUserId(userId);
        m.setType(type);
        m.setTitle(title);
        m.setContent(content);
        m.setRelatedId(relatedId);
        m.setIsRead(0);
        m.setCreatedAt(LocalDateTime.now());
        messageMapper.insert(m);
    }

    /** 当前用户的消息列表 */
    public List<Map<String, Object>> myList() {
        Long me = UserContext.requireUserId();
        List<Message> list = messageMapper.selectList(new LambdaQueryWrapper<Message>()
                .eq(Message::getUserId, me)
                .orderByDesc(Message::getCreatedAt)
                .last("limit 50"));
        return list.stream().map(this::toView).collect(java.util.stream.Collectors.toList());
    }

    /** 未读数 */
    public int unreadCount() {
        Long me = UserContext.requireUserId();
        Long c = messageMapper.selectCount(new LambdaQueryWrapper<Message>()
                .eq(Message::getUserId, me)
                .eq(Message::getIsRead, 0));
        return c == null ? 0 : c.intValue();
    }

    public int markAllRead() {
        Long me = UserContext.requireUserId();
        return messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                .eq(Message::getUserId, me)
                .eq(Message::getIsRead, 0)
                .set(Message::getIsRead, 1));
    }

    public int markOneRead(Long id) {
        Long me = UserContext.requireUserId();
        return messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                .eq(Message::getId, id)
                .eq(Message::getUserId, me)
                .set(Message::getIsRead, 1));
    }

    private Map<String, Object> toView(Message m) {
        Map<String, Object> v = new HashMap<>();
        v.put("id", m.getId());
        v.put("type", labelOf(m.getType()));
        v.put("title", m.getTitle());
        v.put("sub", m.getContent());
        v.put("time", relativeTime(m.getCreatedAt()));
        v.put("unread", m.getIsRead() == null || m.getIsRead() == 0);
        v.put("relatedId", m.getRelatedId());
        return v;
    }

    private String labelOf(String type) {
        switch (type == null ? "" : type) {
            case "activity": return "活动";
            case "review":   return "评阅";
            case "system":   return "通知";
            case "consult":  return "咨询";
            default:         return "互动";
        }
    }

    private static final DateTimeFormatter YM = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private String relativeTime(LocalDateTime t) {
        if (t == null) return "";
        long min = ChronoUnit.MINUTES.between(t, LocalDateTime.now());
        if (min < 1) return "刚刚";
        if (min < 60) return min + "分钟前";
        long h = min / 60;
        if (h < 24) return h + "小时前";
        long d = h / 24;
        if (d == 1) return "昨天";
        if (d < 7) return d + "天前";
        return t.format(YM);
    }
}
