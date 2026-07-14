package com.interviewai.controller;

import com.interviewai.common.Result;
import com.interviewai.service.PdfService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.util.Map;

/**
 * 文件处理控制器 — 简历上传/解析
 */
@Slf4j
@RestController
@RequestMapping("/api/file")
@Tag(name = "文件模块", description = "简历文件上传与解析")
public class FileController {

    @Resource
    private PdfService pdfService;

    @PostMapping("/resume/upload")
    @Operation(summary = "上传简历文件", description = "上传 PDF/TXT 简历文件，自动提取文字内容")
    public Result<Map<String, String>> uploadResume(
            @RequestParam("file") MultipartFile file) {
        String text = pdfService.parseResume(file);
        return Result.success(Map.of(
                "content", text,
                "filename", file.getOriginalFilename(),
                "message", "简历解析成功，共 " + text.length() + " 字符"
        ));
    }
}
