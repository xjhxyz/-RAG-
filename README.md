# RAG 知识库问答系统

基于 Spring Boot + LangChain4j + Ollama 的本地知识库问答系统。

## 快速开始

### 1. 前置条件

确保已安装并启动 Ollama，拉取模型：
```bash
ollama pull qwen3:8b
```

### 2. 放入你的文档

把 `.txt` 或 `.pdf` 文件放到：
```
src/main/resources/docs/
```
启动时会自动向量化加载。

### 3. 修改配置

编辑 `application.yml`：
```yaml
ollama:
  chat-model: qwen3:8b   # 改成你实际的模型名
```

### 4. 启动

```bash
mvn spring-boot:run
```

---

## API 接口

### 问答
```bash
POST http://localhost:8081/api/rag/ask
Content-Type: application/json

{
  "question": "退款政策是什么？"
}
```

### 只检索（调试用）
```bash
POST http://localhost:8081/api/rag/search
Content-Type: application/json

{
  "query": "退款"
}
```

### 动态新增文档（无需重启）
```bash
POST http://localhost:8081/api/rag/document
Content-Type: application/json

{
  "content": "新的文档内容...",
  "source": "文档名称"
}
```

---

## 架构说明

```
用户提问
   ↓
向量检索（从知识库找最相关的3段）
   ↓
拼接 Prompt（参考文档 + 问题）
   ↓
Ollama 大模型生成答案
   ↓
返回结果
```

## 注意事项

- 内存向量库重启后数据消失，每次启动会重新加载 docs 目录
- 如需持久化，将 `InMemoryEmbeddingStore` 替换为 Chroma 或 PgVector
- 模型名称要和 `ollama list` 显示的一致
