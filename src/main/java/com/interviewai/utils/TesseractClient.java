package com.interviewai.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/**
 * Tesseract OCR 客户端 — 封装 PDFBox 文字提取 + Tesseract OCR 识别
 * <p>
 * 文字型 PDF 直接用 PDFBox 提取，扫描件/图片型 PDF 自动走 Tesseract CLI OCR。
 * 架构对标 {@link DeepSeekClient}：@Component 注入，@Value 配置，纯外部通信层。
 */
@Slf4j
@Component
public class TesseractClient {

    @Value("${tesseract.path}")
    private String tesseractPath;

    @Value("${tesseract.dpi:300}")
    private int ocrDpi;

    @Value("${tesseract.threshold:20}")
    private int ocrThreshold;

    @Value("${tesseract.languages:chi_sim+eng}")
    private String ocrLanguages;

    @Value("${tesseract.oem:3}")
    private String ocrOem;

    @Value("${tesseract.psm:6}")
    private String ocrPsm;

    /**
     * 从 PDF 输入流中提取文字，文字过少时自动走 OCR
     *
     * @param inputStream PDF 文件输入流
     * @return 提取出的文字内容
     */
    public String extractText(InputStream inputStream) throws IOException {
        // PDFBox 不支持 mark/reset，先把流读成字节数组
        byte[] pdfBytes = inputStream.readAllBytes();

        // 第一步：PDFBox 直接提取
        String text = extractTextByPdfBox(new ByteArrayInputStream(pdfBytes));
        if (text != null && text.trim().length() >= ocrThreshold) {
            return text;
        }

        // 第二步：文字过少，尝试 OCR
        int textLen = text != null ? text.trim().length() : 0;
        log.info("PDFBox 提取文字仅 {} 字符，低于阈值 {}，尝试 OCR", textLen, ocrThreshold);
        String ocrText = extractTextByOcr(new ByteArrayInputStream(pdfBytes));
        if (ocrText != null && ocrText.trim().length() > textLen) {
            log.info("OCR 识别成功: {} 字符 (PDFBox 仅 {} 字符)", ocrText.trim().length(), textLen);
            return ocrText;
        }

        // OCR 也没拿到更多内容，返回 PDFBox 结果（可能是空）
        log.warn("OCR 未获得更多文字，返回 PDFBox 结果");
        return text;
    }

    /**
     * PDFBox 直接提取文字（不涉及 OCR）
     */
    private String extractTextByPdfBox(InputStream inputStream) {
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
     */
    private String extractTextByOcr(InputStream inputStream) {
        Path tempDir = null;
        try {
            tempDir = Files.createTempDirectory("pdf_ocr_");

            try (PDDocument document = PDDocument.load(inputStream)) {
                PDFRenderer renderer = new PDFRenderer(document);
                int pageCount = document.getNumberOfPages();
                StringBuilder allText = new StringBuilder();

                for (int i = 0; i < pageCount; i++) {
                    BufferedImage image = renderer.renderImageWithDPI(i, ocrDpi, ImageType.RGB);
                    Path imagePath = tempDir.resolve("page_" + i + ".png");
                    ImageIO.write(image, "png", imagePath.toFile());

                    String outputBase = tempDir.resolve("ocr_page_" + i).toString();
                    String pageText = runTesseract(imagePath.toString(), outputBase);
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
    private String runTesseract(String imagePath, String outputBase) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    tesseractPath, imagePath, outputBase,
                    "-l", ocrLanguages,
                    "--oem", ocrOem,
                    "--psm", ocrPsm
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
            log.error("Tesseract 调用失败（请确认已安装 Tesseract-OCR）: {}", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Tesseract 被中断");
        }
        return "";
    }
}
