package com.labor.edu.service;

import com.labor.edu.common.BizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@Service
public class FileService {

    @Value("${labor.upload.dir}")
    private String uploadDir;

    @Value("${labor.upload.url-prefix}")
    private String urlPrefix;

    /** 上传单个图片文件，返回可访问 URL */
    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BizException("文件为空");
        String orig = file.getOriginalFilename() == null ? "file.jpg" : file.getOriginalFilename();
        String ext = "";
        int i = orig.lastIndexOf('.');
        if (i > 0) ext = orig.substring(i);
        String datePath = LocalDate.now().toString();
        String name = UUID.randomUUID().toString().replace("-", "") + ext;
        File dir = new File(uploadDir, datePath);
        if (!dir.exists() && !dir.mkdirs()) throw new BizException("创建目录失败");
        File dest = new File(dir, name);
        try {
            file.transferTo(dest);
        } catch (IOException e) {
            log.error("save file failed", e);
            throw new BizException("文件保存失败");
        }
        return urlPrefix + datePath + "/" + name;
    }
}
