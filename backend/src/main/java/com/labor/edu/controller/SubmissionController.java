package com.labor.edu.controller;

import com.labor.edu.common.R;
import com.labor.edu.entity.Submission;
import com.labor.edu.service.FileService;
import com.labor.edu.service.SubmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/submissions")
@RequiredArgsConstructor
public class SubmissionController {

    private final SubmissionService submissionService;
    private final FileService fileService;

    /** 图片上传（返回 URL） */
    @PostMapping("/upload")
    public R<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        String url = fileService.uploadImage(file);
        Map<String, Object> m = new HashMap<>();
        m.put("url", url);
        return R.ok(m);
    }

    /** 学生提交 */
    @PostMapping
    public R<Submission> submit(@RequestBody Map<String, Object> body) {
        Long activityId = Long.parseLong(body.get("activityId").toString());
        String content = (String) body.get("content");
        @SuppressWarnings("unchecked")
        List<String> images = (List<String>) body.get("images");
        return R.ok(submissionService.submit(activityId, content, images));
    }

    /** 学生查自己在某活动的提交 */
    @GetMapping("/mine")
    public R<Submission> mine(@RequestParam Long activityId) {
        return R.ok(submissionService.myByActivity(activityId));
    }

    /** 教师：待评阅列表 */
    @GetMapping("/pending")
    public R<List<Map<String, Object>>> pending(@RequestParam(required = false) Integer limit) {
        return R.ok(submissionService.pendingReviews(limit));
    }

    /** 教师：某活动的所有提交 */
    @GetMapping("/by-activity")
    public R<List<Map<String, Object>>> byActivity(@RequestParam Long activityId) {
        return R.ok(submissionService.byActivity(activityId));
    }

    /** 教师：评阅 */
    @PostMapping("/{id}/review")
    public R<Submission> review(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer score = body.get("score") == null ? null : Integer.parseInt(body.get("score").toString());
        String comment = (String) body.get("comment");
        return R.ok(submissionService.review(id, score, comment));
    }
}
