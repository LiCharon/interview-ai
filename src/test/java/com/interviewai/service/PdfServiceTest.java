package com.interviewai.service;

import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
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
 * PdfService 单元测试
 * <p>
 * 每个测试编码"为什么这个行为重要"——简历解析是面试流程入口，
 * 解析错误会导致 AI 出题完全偏离候选人实际经历。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PdfService")
class PdfServiceTest {

    @Mock
    private TesseractClient tesseractClient;

    @InjectMocks
    private PdfService pdfService;

    @Nested
    @DisplayName("parseResume")
    class ParseResume {

        @Test
        @DisplayName("TXT 简历逐字节保留原样→内容丢失会导致 AI 基于残缺简历出题，"
                + "面试全程方向错误")
        void preservesFullTextContentForAccurateAiQuestioning() {
            // 简历中具体项目名、技术栈、量化数据的每个字都影响出题质量
            String content = "张三\nJava开发工程师\n主导Q3订单系统重构，QPS从200提升到2000\n";
            MockMultipartFile file = new MockMultipartFile(
                    "file", "resume.txt", "text/plain",
                    content.getBytes(StandardCharsets.UTF_8)
            );

            String result = pdfService.parseResume(file);

            // 逐字节一致性——任何截断或编码转换都会破坏简历信息
            assertThat(result).isEqualTo(content);
            // 关键数据点可被下游提取
            assertThat(result).contains("QPS从200提升到2000");
        }

        @Test
        @DisplayName("PDF 文件委托 TesseractClient→服务层不直接依赖 PDFBox/OCR 实现，"
                + "TesseractClient 内部有 PDFBox→OCR 降级逻辑，"
                + "如果这里绕开 TesseractClient 直接调 PDFBox，扫描件简历会静默返回空文本")
        void delegatesToTesseractClientNotDirectPdfBox() throws IOException {
            String extractedText = "张三  Java工程师  3年经验";
            MockMultipartFile file = new MockMultipartFile(
                    "file", "resume.pdf", "application/pdf",
                    "%PDF-1.4 fake pdf content".getBytes()
            );
            when(tesseractClient.extractText(any(InputStream.class)))
                    .thenReturn(extractedText);

            String result = pdfService.parseResume(file);

            // 验证走的是 TesseractClient 而非内部直接解析
            assertThat(result).isEqualTo(extractedText);
        }

        @Test
        @DisplayName("PDF 提取文字过少→拒绝：扫描件 OCR 失败或空 PDF 返回空白，"
                + "不拦截会导致 AI 收到空简历出题，整场面试作废")
        void rejectsPdfWithTooLittleTextToPreventEmptyInterview() throws IOException {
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
        @DisplayName("空文件→拒绝：不拦截会导致 new String(空字节) 返回空串，"
                + "绕过后续所有校验，AI 收到空内容照样出题")
        void rejectsEmptyFileToPreventSilentEmptyResume() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "empty.txt", "text/plain", new byte[0]
            );

            assertThatThrownBy(() -> pdfService.parseResume(file))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("文件不能为空");
        }

        @Test
        @DisplayName("不支持的格式→拒绝 FILE_TYPE_NOT_SUPPORT：JPG/PNG/DOCX 等非 PDF/TXT 文件，"
                + "前端 Accept 属性可能被绕过，服务端是最后防线。"
                + "必须精确返回 FILE_TYPE_NOT_SUPPORT 而非通用错误码，"
                + "否则前端无法给出'请上传PDF或TXT格式'的友好提示")
        void rejectsUnsupportedFormatWithSpecificErrorCode() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "photo.jpg", "image/jpeg", "fake-image".getBytes()
            );

            assertThatThrownBy(() -> pdfService.parseResume(file))
                    .isInstanceOf(BusinessException.class)
                    // 关键：错误码必须精确匹配，前端根据 code 决定提示文案
                    .extracting("code")
                    .isEqualTo(ResultCode.FILE_TYPE_NOT_SUPPORT.getCode());
        }

        @Test
        @DisplayName("文件名为 null→拒绝：MockMultipartFile 构造函数内部把 null 转为 ''，"
                + "如果不用纯 Mockito mock 就无法触发此分支。"
                + "此测试确保 null 和 '' 被区分——null 是上传异常（拒绝），"
                + "'' 同样走格式校验但不应 NPE")
        void rejectsNullFilenameToPreventNpe() {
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
