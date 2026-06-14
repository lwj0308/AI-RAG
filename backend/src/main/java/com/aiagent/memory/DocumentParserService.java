package com.aiagent.memory;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.parser.TextDocumentParser;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import dev.langchain4j.data.document.parser.apache.poi.ApachePoiDocumentParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 文档解析服务
 *
 * 小白讲解：
 * 用户上传的文档（PDF、Word(.docx)、TXT、Markdown）需要先被"读取"成纯文本
 * 不同的文件格式需要不同的解析器：
 *   - PDF: Apache PDFBox
 *   - Word (.docx): Apache POI
 *   - TXT/Markdown: 直接读取文本
 */
@Slf4j
@Service
public class DocumentParserService {

    /** 默认文件扩展名 */
    private static final String DEFAULT_FILE_EXTENSION = "txt";

    /**
     * 根据文件路径读取文档内容
     *
     * 小白讲解：
     * 用 switch 表达式替代 if-else 链，更紧凑。
     * 先根据扩展名选择解析器，再统一调用 loadDocument，
     * 消除了原来每个分支都重复写 FileSystemDocumentLoader.loadDocument() 的问题。
     *
     * @param filePath 文件的完整路径
     * @return LangChain4j 的 Document 对象（包含纯文本内容）
     */
    public Document parse(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("文件路径不能为空");
        }

        Path path = Path.of(filePath);
        String extension = getFileExtension(path.getFileName().toString());

        log.info("📖 开始解析文件: {}", path.getFileName());

        // 根据扩展名选择解析器（switch 表达式，比 if-else 链更紧凑）
        DocumentParser parser = switch (extension) {
            case "pdf" -> new ApachePdfBoxDocumentParser();
            case "docx" -> new ApachePoiDocumentParser();
            case "txt", "md", "markdown" -> new TextDocumentParser();
            default -> {
                log.warn("⚠️ 未知文件类型，按纯文本处理: {}", extension);
                yield new TextDocumentParser();
            }
        };

        Document document = FileSystemDocumentLoader.loadDocument(path, parser);
        log.info("✅ 解析完成，文件大小: {} 字符", document.text().length());
        return document;
    }

    /**
     * 读取文件为字节数组（用于保存上传的文件）
     */
    public byte[] readFileToBytes(String filePath) throws IOException {
        return Files.readAllBytes(Paths.get(filePath));
    }

    /**
     * 获取文件扩展名
     */
    public String getFileExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) return DEFAULT_FILE_EXTENSION;
        return fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
    }
}
