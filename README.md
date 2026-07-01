# AI PR Review Assistant

一个基于 Vue 3 + Spring Boot + MySQL 的 AI 代码评审工具。用户输入 GitHub Pull Request 链接后，系统会自动拉取 PR 变更，构建 Review 上下文，生成 PR 总结、风险识别和可复制的 Review 建议。

## 功能范围

- GitHub PR URL 解析
- PR metadata 拉取：标题、作者、分支、增删行数
- PR changed files 拉取：文件路径、状态、patch diff
- 异步分析任务：PENDING / RUNNING / COMPLETED / FAILED
- AI Review 输出：
  - PR 变更总结
  - 整体风险等级
  - 文件级风险等级
  - Review finding：文件、行号、严重级别、置信度、问题说明、修改建议
- 未配置 AI Key 时自动降级到本地启发式规则，方便演示完整链路
- Vue 页面展示：最近任务、任务状态、文件列表、diff、Review 建议复制

## 技术栈

前端：

```text
Vue 3 + TypeScript + Vite + Vue Router + Element Plus + Axios
```

后端：

```text
Spring Boot 3 + Java 17 + Spring Web + Spring Data JPA + MySQL
```

AI：

```text
OpenAI-compatible Chat Completions API
```

## 项目结构

```text
.
├── backend                 # Spring Boot 后端
├── frontend                # Vue 前端
├── sql/schema.sql          # MySQL 初始化表结构
├── docker-compose.yml      # 本地 MySQL
└── docs/design.md          # 系统设计说明
```

## 本地运行

### 1. 启动 MySQL

```bash
docker compose up -d mysql
```

默认数据库配置：

```text
MYSQL_HOST=localhost
MYSQL_PORT=3306
MYSQL_DATABASE=pr_review
MYSQL_USER=root
MYSQL_PASSWORD=123456
```

### 2. 启动后端

```bash
cd backend
mvn spring-boot:run
```

如需接入真实 AI 模型：

```bash
export AI_BASE_URL=https://api.openai.com/v1
export AI_API_KEY=你的模型密钥
export AI_MODEL=gpt-4o-mini
mvn spring-boot:run
```

没有 `AI_API_KEY` 时，后端会使用本地启发式分析规则，仍然可以跑完整流程。

如果本机 8080 或 3306 已被占用，可以这样指定端口：

```bash
MYSQL_PORT=3307 SERVER_PORT=8081 mvn spring-boot:run
```

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

如果后端不是 8080，前端启动时指定 API 地址：

```bash
VITE_API_BASE_URL=http://localhost:8081/api npm run dev
```

访问：

```text
http://localhost:5173
```

## API

创建分析任务：

```http
POST /api/review-tasks
Content-Type: application/json

{
  "prUrl": "https://github.com/org/repo/pull/123",
  "githubToken": "可选，私有仓库或更高 API 限额时填写"
}
```

`prUrl` 也支持省略协议，例如 `github.com/org/repo/pull/123`。

查询分析结果：

```http
GET /api/review-tasks/{taskId}
```

最近任务：

```http
GET /api/review-tasks
```

## 环境变量

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | 后端端口 |
| `MYSQL_HOST` | `localhost` | MySQL 地址 |
| `MYSQL_PORT` | `3306` | MySQL 端口 |
| `MYSQL_DATABASE` | `pr_review` | 数据库名 |
| `MYSQL_USER` | `root` | 数据库用户名 |
| `MYSQL_PASSWORD` | `123456` | 数据库密码 |
| `AI_BASE_URL` | `https://api.openai.com/v1` | OpenAI-compatible API 地址 |
| `AI_API_KEY` | 空 | AI 密钥，空值时走启发式分析 |
| `AI_MODEL` | `gpt-4o-mini` | 模型名 |
| `AI_MAX_CONTEXT_CHARS` | `55000` | 传给模型的最大上下文字符数 |

## 设计重点

这个项目不把 AI 当作完全自动化 Reviewer，而是把 AI 放在辅助位置：先帮助 Reviewer 建立上下文，再指出高风险区域，最后生成可人工确认的 Review 草稿。这样能兼顾效率、准确性和团队可接受度。

详细设计见 [docs/design.md](docs/design.md)。
