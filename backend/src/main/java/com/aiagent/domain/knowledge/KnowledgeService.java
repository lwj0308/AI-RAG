package com.aiagent.domain.knowledge;

import com.aiagent.infra.exception.BusinessException;
import com.aiagent.infra.config.AiProperties;
import com.aiagent.entity.KnowledgeDoc;
import com.aiagent.mapper.KnowledgeDocMapper;
import com.aiagent.memory.vectorstore.VectorStoreService;
import com.aiagent.memory.DocumentParserService;
import dev.langchain4j.data.document.Document;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 知识库服务
 *
 * 小白讲解：
 * 负责管理用户上传的文档
 *
 * 工作流程：
 * 1. 用户上传文件（PDF/Word/TXT/Markdown）
 * 2. 文件保存到服务器磁盘
 * 3. 解析文件内容为纯文本
 * 4. 切分文本、生成向量、存入向量库（RAG 步骤）
 * 5. 返回给用户：上传成功
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final KnowledgeDocMapper knowledgeDocMapper;
    private final DocumentParserService documentParserService;
    private final VectorStoreService vectorStoreService;
    private final AiProperties aiProperties;

    /** 支持的文件扩展名 */
    private static final java.util.Set<String> SUPPORTED_EXTENSIONS = java.util.Set.of(
            ".pdf", ".doc", ".docx", ".txt", ".md", ".markdown"
    );

    /** 最大文件大小：50MB */
    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024;

    /**
     * 校验上传文件的大小和类型
     * 小白讲解：把校验逻辑放在 Service 层，Controller 只管接收请求和返回结果
     * 这样其他地方如果也需要上传文件，就不用重复写校验代码了
     *
     * @param file 上传的文件
     * @throws BusinessException 文件过大或不支持该格式时抛出
     */
    public void validateFile(MultipartFile file) {
        // 检查文件大小（最大 50MB）
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException("文件过大，最大支持 50MB");
        }

        // 检查文件类型
        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new BusinessException("文件名不能为空");
        }
        String lower = filename.toLowerCase();
        boolean supported = SUPPORTED_EXTENSIONS.stream().anyMatch(lower::endsWith);
        if (!supported) {
            throw new BusinessException("不支持的文件格式，请上传 PDF/Word/TXT/Markdown");
        }
    }

    /**
     * 上传并处理文档
     *
     * 小白讲解：
     * 这是知识库上传的"总指挥"，它协调三个步骤：
     * 1. 保存文件到磁盘
     * 2. 在数据库中创建记录
     * 3. 解析文档并向量化
     * 任何一步失败都会自动清理已完成的步骤，不留垃圾数据
     *
     * @param file 用户上传的文件
     * @return 文档实体（包含处理状态）
     */
    public KnowledgeDoc uploadAndProcess(MultipartFile file) {
        String originalFileName = file.getOriginalFilename();
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new BusinessException("文件名不能为空");
        }
        log.info("📤 收到上传文件: {}", originalFileName);

        // 步骤1：保存文件到磁盘
        Path targetPath = saveFileToDisk(file, originalFileName);

        // 步骤2：在数据库中创建记录
        KnowledgeDoc doc = createDocRecord(originalFileName, targetPath, file.getSize());

        // 步骤3：解析文档并向量化（RAG 核心）
        try {
            return processAndVectorize(doc, targetPath, originalFileName);
        } catch (Exception e) {
            log.error("❌ 文档处理失败: {}，清理数据", originalFileName, e);
            cleanupOnFailure(doc.getId(), targetPath);
            throw new BusinessException("文档处理失败，请检查文件格式是否正确");
        }
    }

    /**
     * 保存上传文件到磁盘
     *
     * 小白讲解：
     * 把用户上传的文件保存到服务器磁盘上。
     * 文件名用 UUID 前缀防止重名覆盖，同时去除路径穿越字符防止攻击。
     *
     * @param file 上传的文件
     * @param originalFileName 原始文件名
     * @return 文件保存的路径
     */
    private Path saveFileToDisk(MultipartFile file, String originalFileName) {
        String storagePath = aiProperties.getKnowledge().getStoragePath();
        File dir = new File(storagePath);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        // 生成唯一文件名（防止重名覆盖）
        // 白名单方式：只保留字母、数字、中文、下划线、连字符、点号，其余替换为下划线
        String safeFileName = originalFileName.replaceAll("[^a-zA-Z0-9\\u4e00-\\u9fa5._\\-]", "_");
        String uniqueFileName = UUID.randomUUID().toString().substring(0, 8) + "_" + safeFileName;
        Path targetPath = Paths.get(storagePath, uniqueFileName);

        try {
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            log.info("   文件已保存到: {}", targetPath);
        } catch (IOException e) {
            log.error("❌ 文件保存失败", e);
            throw new BusinessException("文件保存失败，请重试");
        }

        return targetPath;
    }

    /**
     * 在数据库中创建文档记录
     *
     * 小白讲解：
     * 文件保存成功后，在数据库里记录一下这个文件的信息。
     * 如果数据库保存失败，要把已经保存到磁盘的文件也删掉，保持一致性。
     *
     * @param originalFileName 原始文件名
     * @param targetPath 文件路径
     * @param fileSize 文件大小
     * @return 文档实体
     */
    private KnowledgeDoc createDocRecord(String originalFileName, Path targetPath, long fileSize) {
        String fileExt = documentParserService.getFileExtension(originalFileName);

        KnowledgeDoc doc = new KnowledgeDoc();
        doc.setFileName(originalFileName);
        doc.setFileType(fileExt);
        doc.setFilePath(targetPath.toString());
        doc.setFileSize(fileSize);
        doc.setStatus("processing");
        doc.setCreatedAt(LocalDateTime.now());

        try {
            knowledgeDocMapper.insert(doc);
        } catch (Exception e) {
            // 数据库保存失败，清理已保存的文件
            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException ex) {
                log.warn("⚠️ 清理磁盘文件失败: {}", ex.getMessage());
            }
            throw new BusinessException("数据库保存失败，请重试");
        }

        return doc;
    }

    /**
     * 解析文档并向量化（RAG 核心步骤）
     *
     * 小白讲解：
     * 这是知识库最核心的步骤：
     * 1. 把文件解析成纯文本（PDF/Word → 文字）
     * 2. 把文本切成小段，每段生成一个向量（数字指纹）
     * 3. 把向量存到向量库，以后用户提问就能检索到相关内容
     *
     * @param doc 文档实体
     * @param filePath 文件路径
     * @param originalFileName 原始文件名
     * @return 处理完成的文档实体
     */
    private KnowledgeDoc processAndVectorize(KnowledgeDoc doc, Path filePath, String originalFileName) {
        // 解析文档为纯文本
        Document document = documentParserService.parse(filePath.toString());

        // 生成向量并存入向量库
        int chunkCount = vectorStoreService.addDocument(doc.getId(), originalFileName, document);

        // 更新状态为 ready（就绪）
        doc.setStatus("ready");
        doc.setChunkCount(chunkCount);
        knowledgeDocMapper.updateById(doc);

        log.info("✅ 文档 {} 处理完成，共 {} 段", originalFileName, chunkCount);
        return doc;
    }

    /**
     * 上传失败时清理已产生的数据
     *
     * 小白讲解：
     * 上传失败了就要"打扫干净"——把数据库记录和磁盘文件都删掉，不留垃圾数据。
     *
     * @param docId 文档 ID
     * @param filePath 文件路径
     */
    private void cleanupOnFailure(Long docId, Path filePath) {
        try {
            knowledgeDocMapper.deleteById(docId);
        } catch (Exception ex) {
            log.warn("⚠️ 清理数据库记录失败: {}", ex.getMessage());
        }

        try {
            Files.deleteIfExists(filePath);
        } catch (Exception ex) {
            log.warn("⚠️ 清理磁盘文件失败: {}", ex.getMessage());
        }
    }

    /**
     * 获取所有文档列表
     */
    public List<KnowledgeDoc> getAllDocs() {
        return knowledgeDocMapper.selectList(null);
    }

    /**
     * 根据 ID 获取文档
     */
    public KnowledgeDoc getDocById(Long id) {
        return knowledgeDocMapper.selectById(id);
    }

    /**
     * 删除文档
     * 同时删除：数据库记录、磁盘文件、向量数据
     */
    public void deleteDoc(Long id) {
        KnowledgeDoc doc = knowledgeDocMapper.selectById(id);
        if (doc == null) {
            log.warn("⚠️ 文档不存在: {}", id);
            return;
        }

        log.info("🗑️ 删除文档: {}", doc.getFileName());

        // 1. 从向量库删除
        vectorStoreService.removeDocument(id);

        // 2. 从磁盘删除
        try {
            if (doc.getFilePath() != null) {
                Files.deleteIfExists(Paths.get(doc.getFilePath()));
            }
        } catch (IOException e) {
            log.warn("⚠️ 磁盘文件删除失败: {}", doc.getFilePath());
        }

        // 3. 从数据库删除
        knowledgeDocMapper.deleteById(id);
        log.info("✅ 文档删除完成");
    }
}
