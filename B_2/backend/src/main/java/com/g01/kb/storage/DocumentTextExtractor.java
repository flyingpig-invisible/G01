package com.g01.kb.storage;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.text.TextContentRenderer;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;

/**
 * 原生 Java 库抽取文本：Markdown / TXT / PDF / Word
 */
@Slf4j
@Component
public class DocumentTextExtractor {

    private final Parser markdownParser = Parser.builder().build();
    private final TextContentRenderer textRenderer = TextContentRenderer.builder().build();

    public String extract(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        try {
            if (name.endsWith(".md") || name.endsWith(".markdown")) {
                return markdownToText(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            }
            if (name.endsWith(".txt")) {
                return normalize(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            }
            if (name.endsWith(".pdf")) {
                return extractPdf(file);
            }
            if (name.endsWith(".docx")) {
                return extractDocx(file);
            }
            throw new IllegalArgumentException("不支持的文件类型：" + file.getName());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("文件解析失败: {}", file.getName(), e);
            throw new IllegalStateException("文件解析失败：" + e.getMessage(), e);
        }
    }

    /**
     * Markdown 转纯文本：去掉标题、加粗、表格标记等，只保留可检索的正文
     */
    private String markdownToText(String markdown) {
        Node document = markdownParser.parse(markdown);
        String plain = textRenderer.render(document);
        return normalize(plain);
    }

    private String extractPdf(File file) throws Exception {
        try (PDDocument document = Loader.loadPDF(file)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return normalize(stripper.getText(document));
        }
    }

    private String extractDocx(File file) throws Exception {
        try (InputStream in = new FileInputStream(file); XWPFDocument document = new XWPFDocument(in)) {
            try (XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
                return normalize(extractor.getText());
            }
        }
    }

    private String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\r\n", "\n")
                .replace('\u00a0', ' ')
                .replaceAll("[ \\t]+\\n", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }
}