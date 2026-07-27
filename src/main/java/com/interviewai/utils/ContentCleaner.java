package com.interviewai.utils;

import java.util.regex.Pattern;

/**
 * 笔记内容清洗器 — 管道入口统一去除格式噪声
 * <p>
 * Markdown/HTML/PDF 等来源的内容在进入 Embedding、BM25、Reranker、LLM 之前，
 * 先清洗为纯文本。原始内容不做修改（数据库存原文），清洗仅在管道入口进行。
 * <p>
 * 三种清洗策略：
 * <ul>
 *   <li>{@link #forEmbedding(String)} — 用于向量化和 BM25 索引，彻底去除格式标记</li>
 *   <li>{@link #forReranker(String)} — 用于 Reranker 精排，和 embedding 同策略</li>
 *   <li>{@link #forLLM(String, int)} — 用于 LLM 上下文，保留标题层级结构</li>
 * </ul>
 */
public class ContentCleaner {

    // ==================== 用于 Embedding / BM25 / Reranker ====================

    private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+", Pattern.MULTILINE);
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern ITALIC = Pattern.compile("(?<![*])\\*(?!=[*])(.+?)(?<![*])\\*(?![*])");
    private static final Pattern INLINE_CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)\\]\\([^)]+\\)");
    private static final Pattern LINK_WITH_URL = Pattern.compile("\\[([^\\]]+)\\]\\(([^)]+)\\)");
    private static final Pattern IMAGE = Pattern.compile("!\\[[^\\]]*\\]\\([^)]+\\)");
    private static final Pattern CODE_BLOCK = Pattern.compile("```[\\s\\S]*?```");
    private static final Pattern UL_DASH = Pattern.compile("^[-*]\\s+", Pattern.MULTILINE);
    private static final Pattern OL = Pattern.compile("^\\d+\\.\\s+", Pattern.MULTILINE);
    private static final Pattern BLOCKQUOTE = Pattern.compile("^>\\s+", Pattern.MULTILINE);
    private static final Pattern HR = Pattern.compile("^[-*_]{3,}\\s*$", Pattern.MULTILINE);
    private static final Pattern HTML_TAG = Pattern.compile("<[^>]+>");
    private static final Pattern MULTI_NL = Pattern.compile("\\n{3,}");
    private static final Pattern WHITESPACE = Pattern.compile("[ \\t]{2,}");

    /** 为向量化和 BM25 清洗：彻底去除格式标记，只保留纯文本内容 */
    public static String forEmbedding(String text) {
        if (text == null || text.isEmpty()) return "";

        String cleaned = text;
        cleaned = CODE_BLOCK.matcher(cleaned).replaceAll("");       // 去掉围栏代码块
        cleaned = IMAGE.matcher(cleaned).replaceAll("");            // 去掉图片
        cleaned = LINK.matcher(cleaned).replaceAll("$1");           // [text](url) → text
        cleaned = BOLD.matcher(cleaned).replaceAll("$1");           // **bold** → bold
        cleaned = ITALIC.matcher(cleaned).replaceAll("$1");         // *italic* → italic
        cleaned = INLINE_CODE.matcher(cleaned).replaceAll("$1");   // `code` → code
        cleaned = HEADING.matcher(cleaned).replaceAll("");          // 去掉 # ## ###
        cleaned = UL_DASH.matcher(cleaned).replaceAll("");          // 去掉 - * 列表标记
        cleaned = OL.matcher(cleaned).replaceAll("");               // 去掉 1. 2. 列表标记
        cleaned = BLOCKQUOTE.matcher(cleaned).replaceAll("");       // 去掉 > 引用标记
        cleaned = HR.matcher(cleaned).replaceAll("");               // 去掉 --- 分隔线
        cleaned = HTML_TAG.matcher(cleaned).replaceAll("");         // 去掉残余 HTML 标签
        cleaned = MULTI_NL.matcher(cleaned).replaceAll("\n\n");     // 压缩多空行
        cleaned = WHITESPACE.matcher(cleaned).replaceAll(" ");      // 压缩多空格
        return cleaned.trim();
    }

    /** 和 forEmbedding 同策略 */
    public static String forReranker(String text) {
        return forEmbedding(text);
    }

    // ==================== 用于 LLM 上下文 ====================

    /**
     * 为 LLM 上下文清洗：保留标题和列表结构（帮助 LLM 理解文档层次），
     * 去掉纯格式标记，按 maxChars 截断。
     */
    public static String forLLM(String text, int maxChars) {
        if (text == null || text.isEmpty()) return "";

        String cleaned = text;
        cleaned = CODE_BLOCK.matcher(cleaned).replaceAll("[代码块]");    // 占位符
        cleaned = IMAGE.matcher(cleaned).replaceAll("[图片]");
        cleaned = LINK_WITH_URL.matcher(cleaned).replaceAll("$1");      // [text](url) → text
        cleaned = BOLD.matcher(cleaned).replaceAll("$1");
        cleaned = ITALIC.matcher(cleaned).replaceAll("$1");
        cleaned = INLINE_CODE.matcher(cleaned).replaceAll("$1");
        cleaned = HTML_TAG.matcher(cleaned).replaceAll("");
        cleaned = BLOCKQUOTE.matcher(cleaned).replaceAll("");           // > 引用保留文字
        cleaned = HR.matcher(cleaned).replaceAll("");
        cleaned = MULTI_NL.matcher(cleaned).replaceAll("\n\n");
        cleaned = WHITESPACE.matcher(cleaned).replaceAll(" ");
        cleaned = cleaned.trim();

        if (cleaned.length() <= maxChars) return cleaned;
        // 尽量在段落边界截断
        int cut = cleaned.lastIndexOf("\n\n", maxChars);
        if (cut > maxChars / 2) {
            return cleaned.substring(0, cut);
        }
        return cleaned.substring(0, maxChars);
    }
}
