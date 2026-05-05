package com.labor.edu.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.labor.edu.common.BizException;
import com.labor.edu.common.R;
import com.labor.edu.common.UserContext;
import com.labor.edu.dto.ActivityVO;
import com.labor.edu.entity.Activity;
import com.labor.edu.entity.Favorite;
import com.labor.edu.entity.User;
import com.labor.edu.mapper.ActivityMapper;
import com.labor.edu.mapper.FavoriteMapper;
import com.labor.edu.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/favorites")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteMapper favoriteMapper;
    private final ActivityMapper activityMapper;
    private final UserMapper userMapper;

    /** 收藏一个活动 */
    @PostMapping
    public R<Void> add(@RequestBody Map<String, Object> body) {
        Long me = UserContext.requireUserId();
        Long activityId = Long.parseLong(body.get("activityId").toString());
        if (activityMapper.selectById(activityId) == null) throw new BizException("活动不存在");
        Long exist = favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, me).eq(Favorite::getActivityId, activityId));
        if (exist != null && exist > 0) return R.ok();
        Favorite f = new Favorite();
        f.setUserId(me);
        f.setActivityId(activityId);
        f.setCreatedAt(LocalDateTime.now());
        favoriteMapper.insert(f);
        return R.ok();
    }

    /** 取消收藏 */
    @DeleteMapping("/{activityId}")
    public R<Void> remove(@PathVariable Long activityId) {
        Long me = UserContext.requireUserId();
        favoriteMapper.delete(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, me).eq(Favorite::getActivityId, activityId));
        return R.ok();
    }

    /** 是否已收藏 */
    @GetMapping("/check")
    public R<Map<String, Object>> check(@RequestParam Long activityId) {
        Long me = UserContext.requireUserId();
        Long c = favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, me).eq(Favorite::getActivityId, activityId));
        Map<String, Object> r = new HashMap<>();
        r.put("favored", c != null && c > 0);
        return R.ok(r);
    }

    /** 我的收藏列表（带活动详情）*/
    @GetMapping("/my")
    public R<List<ActivityVO>> my() {
        Long me = UserContext.requireUserId();
        List<Favorite> list = favoriteMapper.selectList(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, me)
                .orderByDesc(Favorite::getCreatedAt));
        if (list.isEmpty()) return R.ok(Collections.emptyList());
        List<Long> aIds = list.stream().map(Favorite::getActivityId).collect(Collectors.toList());
        List<Activity> activities = activityMapper.selectBatchIds(aIds);
        Map<Long, Activity> aMap = activities.stream()
                .collect(Collectors.toMap(Activity::getId, x -> x));
        Set<Long> teacherIds = activities.stream().map(Activity::getCreatedBy)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, User> uMap = teacherIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(teacherIds).stream()
                .collect(Collectors.toMap(User::getId, x -> x));
        // 按收藏时间倒序
        List<ActivityVO> result = new ArrayList<>();
        for (Favorite f : list) {
            Activity a = aMap.get(f.getActivityId());
            if (a != null) {
                result.add(ActivityVO.of(a, uMap.get(a.getCreatedBy()), null));
            }
        }
        return R.ok(result);
    }
}
