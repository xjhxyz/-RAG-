package com.example.rag.controller;

import com.example.rag.service.RagService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rag")
@RequiredArgsConstructor
public class RagController {

    private final RagService ragService;

    /**
     * 问答接口
     * POST /api/rag/ask
     * Body: { "question": "你们的退款政策是什么？" }
     */
    @PostMapping("/ask")
    public ResponseEntity<Map<String, String>> ask(@RequestBody Map<String, String> body) {
        String question = body.get("question");
        if (question == null || question.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "question 不能为空"));
        }

        String answer = ragService.ask(question);
        return ResponseEntity.ok(Map.of(
                "question", question,
                "answer", answer
        ));
    }

    /**
     * 检索接口（只返回相关文档片段，不调用大模型，方便调试）
     * POST /api/rag/search
     * Body: { "query": "退款" }
     */
    @PostMapping("/search")
    public ResponseEntity<Map<String, Object>> search(@RequestBody Map<String, String> body) {
        String query = body.get("query");
        if (query == null || query.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "query 不能为空"));
        }

        List<String> results = ragService.search(query);
        return ResponseEntity.ok(Map.of(
                "query", query,
                "count", results.size(),
                "results", results
        ));
    }

    /**
     * 动态新增文档接口（无需重启服务）
     * POST /api/rag/document
     * Body: { "content": "文档内容...", "source": "文档名称" }
     */
    @PostMapping("/document")
    public ResponseEntity<Map<String, String>> addDocument(@RequestBody Map<String, String> body) {
        String content = body.get("content");
        String source = body.getOrDefault("source", "unknown");

        if (content == null || content.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "content 不能为空"));
        }

        ragService.addDocument(content, source);
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "文档已成功加入知识库: " + source
        ));
    }

    /**
     * 健康检查
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
