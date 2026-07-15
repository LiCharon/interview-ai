package com.interviewai.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/**
 * PDF 工具 — 使用 Apache PDFBox 提取文字内容
 * 文字型 PDF 直接用 PDFBox 提取，扫描件/图片型 PDF 通过 Tesseract OCR 识别
 */
@Slf4j
public class PdfUtil {

    /** OCR 触发阈值：PDFBox 提取文字少于该字符数时，自动走 OCR */
    private static final int OCR_THRESHOLD = 20;

    /** OCR 渲染 DPI（越高识别越准，但更慢） */
    private static final int OCR_DPI = 300;

    /**
     * 从 PDF 输入流中提取文字，文字过少时自动走 OCR
     */
    public static String extractText(InputStream inputStream) throws IOException {
        // 默认先尝试 PATH 中的 tesseract
        return extractText(inputStream, "tesseract");
    }

    public static String extractText(InputStream inputStream, String tesseractPath) throws IOException {
        // PDFBox 不支持 mark/reset，先把流读成字节数组
        byte[] pdfBytes = inputStream.readAllBytes();

        // 第一步：PDFBox 直接提取
        String text = extractTextByPdfBox(new ByteArrayInputStream(pdfBytes));
        if (text != null && text.trim().length() >= OCR_THRESHOLD) {
            return text;
        }

        // 第二步：文字过少，尝试 OCR
        int textLen = text != null ? text.trim().length() : 0;
        log.info("PDFBox 提取文字仅 {} 字符，低于阈值 {}，尝试 OCR", textLen, OCR_THRESHOLD);
        String ocrText = extractTextByOcr(new ByteArrayInputStream(pdfBytes), tesseractPath);
        if (ocrText != null && ocrText.trim().length() > textLen) {
            log.info("OCR 识别成功: {} 字符 (PDFBox 仅 {} 字符)", ocrText.trim().length(), textLen);
            return ocrText;
        }

        // OCR 也没拿到更多内容，返回 PDFBox 结果（可能是空）
        log.warn("OCR 未获得更多文字，返回 PDFBox 结果");
        return text;
    }

    /**
     * PDFBox 直接提取文字
     */
    private static String extractTextByPdfBox(InputStream inputStream) {
        try (PDDocument document = PDDocument.load(inputStream)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(document);
            if (text == null) text = "";
            log.info("PDFBox 文字提取: {} 页, {} 字符", document.getNumberOfPages(), text.length());
            return text;
        } catch (IOException e) {
            log.error("PDFBox 文字提取失败", e);
            return "";
        }
    }

    /**
     * OCR 识别：PDFBox 渲染页面为图片 → Tesseract 识别文字
     * 需要系统安装 Tesseract-OCR 并配置中文语言包
     */
    private static String extractTextByOcr(InputStream inputStream, String tesseractPath) {
        Path tempDir = null;
        try {
            // 创建临时目录
            tempDir = Files.createTempDirectory("pdf_ocr_");

            try (PDDocument document = PDDocument.load(inputStream)) {
                PDFRenderer renderer = new PDFRenderer(document);
                int pageCount = document.getNumberOfPages();
                StringBuilder allText = new StringBuilder();

                for (int i = 0; i < pageCount; i++) {
                    // 渲染页面为图片
                    BufferedImage image = renderer.renderImageWithDPI(i, OCR_DPI, ImageType.RGB);
                    Path imagePath = tempDir.resolve("page_" + i + ".png");
                    ImageIO.write(image, "png", imagePath.toFile());

                    // 调用 Tesseract
                    String outputBase = tempDir.resolve("ocr_page_" + i).toString();
                    String pageText = runTesseract(tesseractPath, imagePath.toString(), outputBase);
                    if (pageText != null && !pageText.trim().isEmpty()) {
                        allText.append(pageText).append("\n");
                    }
                }

                String result = allText.toString().trim();
                if (result.isEmpty()) {
                    log.warn("OCR 未识别出任何文字，请确认安装了 Tesseract 及中文语言包");
                }
                return result;
            }
        } catch (IOException e) {
            log.error("PDF 渲染或 OCR 过程失败", e);
            return "";
        } finally {
            // 清理临时文件
            if (tempDir != null) {
                try {
                    Files.walk(tempDir)
                            .sorted(Comparator.reverseOrder())
                            .forEach(p -> { try { Files.delete(p); } catch (IOException ignored) {} });
                } catch (IOException ignored) {}
            }
        }
    }

    /**
     * 调用 Tesseract CLI 识别图片文字
     *
     * @param imagePath  图片路径
     * @param outputBase 输出文件基础名（不加扩展名）
     * @return 识别出的文字，失败返回空串
     */
    private static String runTesseract(String tesseractPath, String imagePath, String outputBase) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    tesseractPath, imagePath, outputBase,
                    "-l", "chi_sim+eng",
                    "--oem", "3",
                    "--psm", "6"
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();

            // 必须先消费 stdout 再 waitFor()，否则输出满管道缓冲区 → 进程卡死
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();

            if (exitCode == 0) {
                File txtFile = new File(outputBase + ".txt");
                if (txtFile.exists()) {
                    String text = Files.readString(txtFile.toPath());
                    log.debug("Tesseract 识别 {}: {} 字符", imagePath, text.length());
                    return text;
                }
            } else {
                log.error("Tesseract 返回非 0 ({}): {}", exitCode, output);
            }
        } catch (IOException e) {
            log.error("Tesseract 调用失败（请确认已安装 Tesseract-OCR 并添加到 PATH）: {}", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Tesseract 被中断");
        }
        return "";
    }
}
