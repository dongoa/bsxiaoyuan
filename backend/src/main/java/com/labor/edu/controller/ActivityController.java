package com.labor.edu.controller;

import com.labor.edu.common.R;
import com.labor.edu.dto.ActivityVO;
import com.labor.edu.entity.Activity;
import com.labor.edu.service.ActivityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/activities")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;

    @GetMapping
    public R<List<ActivityVO>> list(@RequestParam(required = false) String category,
                                    @RequestParam(required = false) String status) {
        return R.ok(activityService.list(category, status));
    }

    @GetMapping("/recommended")
    public R<List<ActivityVO>> recommended() {
        return R.ok(activityService.recommended());
    }

    @GetMapping("/{id}")
    public R<ActivityVO> detail(@PathVariable Long id) {
        return R.ok(activityService.detail(id));
    }

    @PostMapping
    public R<Activity> create(@RequestBody Activity body) {
        return R.ok(activityService.create(body));
    }

    @PutMapping("/{id}")
    public R<Activity> update(@PathVariable Long id, @RequestBody Activity body) {
        return R.ok(activityService.update(id, body));
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        activityService.delete(id);
        return R.ok();
    }

    @PostMapping("/{id}/close")
    public R<com.labor.edu.entity.Activity> close(@PathVariable Long id) {
        return R.ok(activityService.close(id));
    }

    @GetMapping("/my-teaching")
    public R<List<ActivityVO>> myTeaching() {
        return R.ok(activityService.myTeaching());
    }

    @GetMapping("/my-enrolled")
    public R<List<ActivityVO>> myEnrolled() {
        return R.ok(activityService.myEnrolled());
    }

    @PostMapping("/{id}/enroll")
    public R<Void> enroll(@PathVariable Long id) {
        activityService.enroll(id);
        return R.ok();
    }
}
