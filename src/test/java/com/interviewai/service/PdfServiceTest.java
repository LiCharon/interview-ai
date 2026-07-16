package com.interviewai.service;

import com.interviewai.common.BusinessException;
import com.interviewai.utils.TesseractClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * PdfService 单元测试 — 简历文件解析
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PdfService - 简历文件解析")
class PdfServiceTest {

    @Mock
    private TesseractClient tesseractClient;

    @InjectMocks
    private PdfService pdfService;

    @Nested
    @DisplayName("parseResume - 文件解析")
    class ParseResume {

        @Test
        @DisplayName("TXT 文件正常解析")
        void shouldParseTextFile() {
            String content = "张三\nJava开发工程师\n3年经验\n";
            MockMultipartFile file = new MockMultipartFile(
                    "file", "resume.txt", "text/plain",
                    content.getBytes(StandardCharsets.UTF_8)
            );

            String result = pdfService.parseResume(file);

            assertThat(result).isEqualTo(content);
        }

        @Test
        @DisplayName("PDF 文件 → 调 TesseractClient 提取文字")
        void shouldParsePdfFile() throws IOException {
            String expectedText = "张三  Java工程师  3年经验";
            MockMultipartFile file = new MockMultipartFile(
                    "file", "resume.pdf", "application/pdf",
                    "%PDF-1.4 fake pdf content".getBytes()
            );
            when(tesseractClient.extractText(any(InputStream.class)))
                    .thenReturn(expectedText);

            String result = pdfService.parseResume(file);

            assertThat(result).isEqualTo(expectedText);
        }

        @Test
        @DisplayName("PDF 提取文字过少 → 抛 FILE_OCR_EMPTY")
        void shouldRejectPdfWithTooLittleText() throws IOException {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "resume.pdf", "application/pdf",
                    "%PDF-1.4 scanned".getBytes()
            );
            when(tesseractClient.extractText(any(InputStream.class)))
                    .thenReturn("  ");

            assertThatThrownBy(() -> pdfService.parseResume(file))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("简历文字过少");
        }

        @Test
        @DisplayName("空文件 → 抛异常")
        void shouldRejectEmptyFile() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "empty.txt", "text/plain", new byte[0]
            );

            assertThatThrownBy(() -> pdfService.parseResume(file))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("文件不能为空");
        }

        @Test
        @DisplayName("不支持的格式 → 抛 FILE_TYPE_NOT_SUPPORT")
        void shouldRejectUnsupportedFormat() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "photo.jpg", "image/jpeg", "fake-image".getBytes()
            );

            assertThatThrownBy(() -> pdfService.parseResume(file))
                    .isInstanceOf(BusinessException.class);
        }

        @Test
        @DisplayName("文件名为 null → 抛异常")
        void shouldRejectNullFilename() {
            // MockMultipartFile 内部会把 null 文件名转成 ""，所以用纯 Mockito mock
            MultipartFile file = mock(MultipartFile.class);
            when(file.isEmpty()).thenReturn(false);
            when(file.getOriginalFilename()).thenReturn(null);

            assertThatThrownBy(() -> pdfService.parseResume(file))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("文件名不能为空");
        }
    }
}
