package com.labor.edu.controller;

import com.labor.edu.common.R;
import com.labor.edu.service.StatsService;
import com.labor.edu.service.SubmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;
    private final SubmissionService submissionService;

    @GetMapping("/my-records")
    public R<List<Map<String, Object>>> myRecords() {
        return R.ok(submissionService.myRecords());
    }

    @GetMapping("/my-categories")
    public R<List<Map<String, Object>>> myCategories() {
        return R.ok(statsService.myCategoryBreakdown());
    }

    @GetMapping("/teacher-dashboard")
    public R<Map<String, Object>> teacherDashboard() {
        return R.ok(statsService.teacherDashboard());
    }

    @GetMapping("/college-rank")
    public R<List<Map<String, Object>>> collegeRank() {
        return R.ok(statsService.collegeRank());
    }

    @GetMapping("/category-distribution")
    public R<List<Map<String, Object>>> categoryDistribution() {
        return R.ok(statsService.categoryDistribution());
    }

    @GetMapping("/students")
    public R<List<Map<String, Object>>> studentStats(@RequestParam(required = false) String keyword) {
        return R.ok(statsService.studentStats(keyword));
    }

    @GetMapping("/attendance")
    public R<List<Map<String, Object>>> attendance(@RequestParam Long activityId) {
        return R.ok(submissionService.attendance(activityId));
    }
}
