package com.interviewai.service;

import com.interviewai.common.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.*;

/**
 * PdfService 单元测试 — 简历文件解析
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PdfService - 简历文件解析")
class PdfServiceTest {

    // tesseract.path 默认值 fallback
    private final PdfService pdfService = new PdfService() {{
        // 注入默认值（测试环境不装 Tesseract 也能跑文字型 PDF 路径）
        try {
            Field field = PdfService.class.getDeclaredField("tesseractPath");
            field.setAccessible(true);
            field.set(this, "tesseract");
        } catch (Exception ignored) {}
    }};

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
            MockMultipartFile file = new MockMultipartFile(
                    "file", null, "text/plain", "content".getBytes()
            );

            assertThatThrownBy(() -> pdfService.parseResume(file))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("文件名不能为空");
        }
    }
}
