package com.interviewai.service;

import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.utils.PdfUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * 简历文件处理服务
 */
@Slf4j
@Service
public class PdfService {

    @Value("${tesseract.path:tesseract}")
    private String tesseractPath;

    /**
     * 上传并解析简历文件
     *
     * @param file 上传的文件（PDF 或 TXT）
     * @return 提取出的文本内容
     */
    public String parseResume(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(ResultCode.FILE_EMPTY);
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null) {
            throw new BusinessException(ResultCode.FILE_NAME_EMPTY);
        }

        String lowerName = originalFilename.toLowerCase();

        try {
            // PDF 文件 → PDFBox 提取文字，扫描件自动走 OCR
            if (lowerName.endsWith(".pdf")) {
                log.info("解析 PDF 简历: {}", originalFilename);
                String text = PdfUtil.extractText(file.getInputStream(), tesseractPath);
                if (text.trim().length() < 10) {
                    throw new BusinessException(ResultCode.FILE_OCR_EMPTY);
                }
                return text;
            }
            // TXT 文件 → 直接读取
            else if (lowerName.endsWith(".txt")) {
                log.info("解析 TXT 简历: {}", originalFilename);
                return new String(file.getBytes(), "UTF-8");
            }
            // 不支持的格式
            else {
                throw new BusinessException(ResultCode.FILE_TYPE_NOT_SUPPORT);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (IOException e) {
            log.error("简历文件读取失败: {}", originalFilename, e);
            throw new BusinessException(ResultCode.FILE_PARSE_ERROR);
        }
    }
}
