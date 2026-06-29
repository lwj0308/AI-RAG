package com.aiagent.controller;

import com.aiagent.dto.Result;
import com.aiagent.entity.KnowledgeDoc;
import com.aiagent.domain.knowledge.KnowledgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 知识库管理接口
 *
 * 小白讲解：
 * 负责文档的上传、查询、删除
 * 上传后文档会被自动解析并向量化，之后就能在聊天中被检索到
 */
@Slf4j
@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    /**
     * 上传文档接口
     *
     * 小白讲解：
     * 前端通过表单上传文件（Content-Type: multipart/form-data）
     * Spring 会自动把文件封装为 MultipartFile 对象
     *
     * @param file 上传的文件（PDF/Word/TXT/Markdown）
     */
    @PostMapping("/upload")
    public Result<Map<String, Object>> uploadDoc(@RequestParam("file") MultipartFile file) {
        log.info("📤 上传文件: {} ({} KB)",
                file.getOriginalFilename(),
                file.getSize() / 1024);

        // 校验文件大小和类型（逻辑下沉到 Service 层）
        // 小白讲解：校验失败会抛 BusinessException，由 GlobalExceptionHandler 统一处理
        // 这里不再用 try-catch 包裹，避免吞掉业务异常的原始错误信息
        knowledgeService.validateFile(file);

        // 上传并处理文档（处理失败会抛 BusinessException，包含具体原因）
        KnowledgeDoc doc = knowledgeService.uploadAndProcess(file);

        // 返回给前端的信息（用 Map.of 构建不可变集合，更简洁安全）
        Map<String, Object> result = Map.of(
                "docId", doc.getId(),
                "fileName", doc.getFileName(),
                "status", doc.getStatus(),
                "chunkCount", doc.getChunkCount()
        );
        return Result.success(result);
    }

    /**
     * 获取文档列表
     */
    @GetMapping("/docs")
    public Result<List<KnowledgeDoc>> getDocs() {
        List<KnowledgeDoc> docs = knowledgeService.getAllDocs();
        return Result.success(docs);
    }

    /**
     * 获取单个文档信息
     */
    @GetMapping("/docs/{id}")
    public Result<KnowledgeDoc> getDoc(@PathVariable Long id) {
        KnowledgeDoc doc = knowledgeService.getDocById(id);
        if (doc == null) {
            return Result.error("文档不存在");
        }
        return Result.success(doc);
    }

    /**
     * 删除文档
     */
    @DeleteMapping("/docs/{id}")
    public Result<Void> deleteDoc(@PathVariable Long id) {
        log.info("🗑️ 删除文档: {}", id);
        knowledgeService.deleteDoc(id);
        return Result.success();
    }

}
