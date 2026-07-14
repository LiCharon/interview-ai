package com.interviewai.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.io.InputStream;

/**
 * PDF 工具 — 使用 Apache PDFBox 提取文字内容
 */
@Slf4j
public class PdfUtil {

    /**
     * 从 PDF 输入流中提取全部文字
     *
     * @param inputStream PDF 文件输入流
     * @return 提取出的文字内容
     */
    public static String extractText(InputStream inputStream) {
        try (PDDocument document = PDDocument.load(inputStream)) {
            PDFTextStripper stripper = new PDFTextStripper();
            // 设置按顺序提取
            stripper.setSortByPosition(true);
            String text = stripper.getText(document);
            log.info("PDF 文字提取成功: {} 页, {} 字符", document.getNumberOfPages(), text.length());
            return text;
        } catch (IOException e) {
            log.error("PDF 文字提取失败", e);
            throw new RuntimeException("PDF 解析失败，请确认文件格式正确");
        }
    }
}
