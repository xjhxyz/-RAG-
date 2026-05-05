package com.example.rag.config;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.parser.TextDocumentParser;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
//import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.ollama.OllamaEmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Configuration
public class RagConfig {

    @Value("${ollama.base-url}")
    private String ollamaBaseUrl;

    @Value("${ollama.chat-model}")
    private String chatModel;

    @Value("${rag.chunk-size}")
    private int chunkSize;

    @Value("${rag.chunk-overlap}")
    private int chunkOverlap;

    /**
     * 对话模型：使用 Ollama 本地大模型
     */
    @Bean
    public ChatLanguageModel chatLanguageModel() {
        return OllamaChatModel.builder()
                .baseUrl(ollamaBaseUrl)
                .modelName(chatModel)
                .timeout(Duration.ofMinutes(3))
                .temperature(0.7)
                .build();
    }

    /**
     * 向量化模型：本地 ONNX 模型，不需要 Ollama，直接内嵌运行
     * 如果想用 Ollama 的 nomic-embed-text，把这里换成 OllamaEmbeddingModel
     */
//    @Bean
//    public EmbeddingModel embeddingModel() {
//        // 方案A：内嵌模型，无需额外安装（推荐新手）
//        return new AllMiniLmL6V2EmbeddingModel();
//
//        // 方案B：使用 Ollama embedding（需要先 ollama pull nomic-embed-text）
//        // return OllamaEmbeddingModel.builder()
//        //         .baseUrl(ollamaBaseUrl)
//        //         .modelName("nomic-embed-text")
//        //         .build();
//    }
    @Bean
    public EmbeddingModel embeddingModel() {
        return OllamaEmbeddingModel.builder()
                .baseUrl(ollamaBaseUrl)
                .modelName("nomic-embed-text")
                .build();
    }
    /**
     * 内存向量库（重启后数据消失，适合演示/开发）
     */
    @Bean
    public EmbeddingStore<TextSegment> embeddingStore() {
        return new InMemoryEmbeddingStore<>();
    }

    /**
     * 检索器：从向量库中找出最相关的 N 段文档
     */
    @Bean
    public ContentRetriever contentRetriever(EmbeddingStore<TextSegment> embeddingStore,
                                              EmbeddingModel embeddingModel) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(3)          // 每次检索返回最相关的3段
                .minScore(0.6)          // 相似度低于0.6的不返回
                .build();
    }

    /**
     * 启动时加载 resources/docs 目录下所有文档
     */
    @Bean
    public EmbeddingStoreIngestor ingestor(EmbeddingStore<TextSegment> embeddingStore,
                                            EmbeddingModel embeddingModel) {
        DocumentSplitter splitter = DocumentSplitters.recursive(chunkSize, chunkOverlap);

        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .documentSplitter(splitter)
                .build();

        // 自动加载文档
        loadDocuments(ingestor);
        return ingestor;
    }

    private void loadDocuments(EmbeddingStoreIngestor ingestor) {
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath:docs/**");

            List<Document> documents = new ArrayList<>();
            for (Resource resource : resources) {
                if (!resource.isReadable()) continue;

                String filename = resource.getFilename();
                if (filename == null) continue;

                try {
                    Document doc;
                    if (filename.endsWith(".pdf")) {
                        DocumentParser parser = new ApachePdfBoxDocumentParser();
                        doc = FileSystemDocumentLoader.loadDocument(
                                Path.of(resource.getURI()), parser);
                    } else if (filename.endsWith(".txt") || filename.endsWith(".md")) {
                        doc = FileSystemDocumentLoader.loadDocument(
                                Path.of(resource.getURI()), new TextDocumentParser());
                    } else {
                        continue;
                    }
                    documents.add(doc);
                    log.info("已加载文档: {}", filename);
                } catch (Exception e) {
                    log.warn("加载文档失败: {}, 原因: {}", filename, e.getMessage());
                }
            }

            if (!documents.isEmpty()) {
                ingestor.ingest(documents);
                log.info("文档向量化完成，共 {} 个文件", documents.size());
            } else {
                log.warn("docs 目录下没有找到文档，请放入 .txt 或 .pdf 文件");
            }

        } catch (IOException e) {
            log.error("加载文档目录失败: {}", e.getMessage());
        }
    }
}
