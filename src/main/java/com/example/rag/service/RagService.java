package com.example.rag.service;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.input.Prompt;
import dev.langchain4j.model.input.PromptTemplate;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RagService {

    private final ChatLanguageModel chatLanguageModel;
    private final ContentRetriever contentRetriever;
    private final EmbeddingStoreIngestor ingestor;

    // Prompt 模板：把检索到的文档片段 + 用户问题拼在一起发给大模型
    private static final PromptTemplate RAG_PROMPT = PromptTemplate.from("""
            你是一个专业的知识库助手，请根据以下【参考文档】回答用户的问题。
            
            【参考文档】
            {{context}}
            
            【用户问题】
            {{question}}
            
            要求：
            1. 只根据参考文档中的内容回答，不要编造
            2. 如果文档中没有相关信息，请明确说明"文档中未找到相关信息"
            3. 回答要简洁、准确，用中文回答
            """);

    /**
     * RAG 问答主流程
     */
    public String ask(String question) {
        log.info("用户提问: {}", question);

        // Step 1：向量检索，找出最相关的文档片段
        List<Content> relevantContents = contentRetriever.retrieve(Query.from(question));

        if (relevantContents.isEmpty()) {
            log.warn("未检索到相关文档，直接用模型回答");
            return chatLanguageModel.generate(question);
        }

        // Step 2：把检索结果拼接成 context
        String context = relevantContents.stream()
                .map(c -> c.textSegment().text())
                .collect(Collectors.joining("\n\n---\n\n"));

        log.info("检索到 {} 段相关内容", relevantContents.size());

        // Step 3：填充 Prompt 模板
        Prompt prompt = RAG_PROMPT.apply(Map.of(
                "context", context,
                "question", question
        ));

        // Step 4：调用大模型生成答案
        String answer = chatLanguageModel.generate(prompt.text());
        log.info("模型回答完成");

        return answer;
    }

    /**
     * 动态新增文档（无需重启）
     */
    public void addDocument(String content, String source) {
        Document doc = Document.from(content, Metadata.from("source", source));
        ingestor.ingest(doc);
        log.info("新增文档已向量化: {}", source);
    }

    /**
     * 只做检索，不调用大模型（调试用）
     */
    public List<String> search(String query) {
        return contentRetriever.retrieve(Query.from(query))
                .stream()
                .map(c -> c.textSegment().text())
                .collect(Collectors.toList());
    }
}
