package com.labor.edu.controller;

import com.labor.edu.common.R;
import com.labor.edu.entity.QrCode;
import com.labor.edu.service.CheckinService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/checkin")
@RequiredArgsConstructor
public class CheckinController {

    private final CheckinService checkinService;
    private final com.labor.edu.mapper.QrCodeMapper qrCodeMapper;

    /** 学生：扫码签到 */
    @PostMapping
    public R<Map<String, Object>> checkin(@RequestBody Map<String, Object> body) {
        String code = (String) body.get("code");
        Double lat = body.get("lat") == null ? null : Double.parseDouble(body.get("lat").toString());
        Double lng = body.get("lng") == null ? null : Double.parseDouble(body.get("lng").toString());
        String deviceId = (String) body.get("deviceId");
        return R.ok(checkinService.checkin(code, lat, lng, deviceId));
    }

    /** 学生：查自己在某活动的签到状态 */
    @GetMapping("/status")
    public R<Map<String, Object>> status(@RequestParam Long activityId) {
        return R.ok(checkinService.myStatus(activityId));
    }

    /** 教师：获取/生成活动二维码 */
    @PostMapping("/qr")
    public R<QrCode> qr(@RequestBody Map<String, Object> body) {
        Long activityId = Long.parseLong(body.get("activityId").toString());
        return R.ok(checkinService.ensureQrCode(activityId));
    }

    /** B17：教师刷新活动码（生成新 code，旧 code 失效）*/
    @PostMapping("/qr/refresh")
    public R<QrCode> refreshQr(@RequestBody Map<String, Object> body) {
        Long activityId = Long.parseLong(body.get("activityId").toString());
        return R.ok(checkinService.refreshQrCode(activityId));
    }

    /** B18：返回活动二维码 PNG（无需登录，code 自身是签到凭据）*/
    @GetMapping(value = "/qr/image", produces = "image/png")
    public byte[] qrImage(@RequestParam Long activityId) {
        QrCode q = qrCodeMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<QrCode>()
                        .eq(QrCode::getActivityId, activityId));
        String text = q != null ? q.getCode() : "qr-act-" + activityId + "-not-generated";
        try {
            com.google.zxing.qrcode.QRCodeWriter writer = new com.google.zxing.qrcode.QRCodeWriter();
            java.util.Map<com.google.zxing.EncodeHintType, Object> hints = new java.util.HashMap<>();
            hints.put(com.google.zxing.EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(com.google.zxing.EncodeHintType.MARGIN, 1);
            com.google.zxing.common.BitMatrix bm = writer.encode(
                    text, com.google.zxing.BarcodeFormat.QR_CODE, 400, 400, hints);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            com.google.zxing.client.j2se.MatrixToImageWriter.writeToStream(bm, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new com.labor.edu.common.BizException("二维码生成失败：" + e.getMessage());
        }
    }

    /** 教师：某活动的签到名单 */
    @GetMapping("/roster")
    public R<List<Map<String, Object>>> roster(@RequestParam Long activityId) {
        return R.ok(checkinService.roster(activityId));
    }
}
