# AI PR Review Assistant 设计说明

## 真实需求

开发者在 Review PR 时最耗时的部分通常不是写评论，而是建立上下文：

- 这个 PR 到底改了什么？
- 哪些文件是核心链路？
- 有没有权限、数据、兼容性风险？
- 测试是否覆盖了主要分支？
- 哪些建议值得评论，哪些只是噪音？

因此本项目的设计目标不是“自动替人 Review”，而是“把 Reviewer 的注意力提前聚焦到高价值区域”。

## 核心链路

```text
用户输入 GitHub PR URL
  -> Spring Boot 创建异步任务
  -> GitHub API 拉取 PR metadata 和 changed files
  -> ContextBuildService 压缩 PR 上下文
  -> AiReviewService 调用模型或启发式规则
  -> ReviewFinding 入库
  -> Vue 前端轮询并展示结果
```

## 上下文获取方式

第一版使用 GitHub Pull Request API 获取：

- PR 标题、作者、base/head 分支、base/head sha
- changed files
- 每个文件的 additions / deletions / patch

上下文构建策略：

1. 先给模型 PR 基本信息，帮助理解变更目的。
2. 再给 changed file overview，帮助模型判断影响面。
3. 最后给 unified diff，要求模型只基于证据输出 finding。
4. 对过大的 patch 做截断，保证响应速度和成本可控。

未来可以继续扩展：

- 拉取被修改函数的完整定义
- 通过 tree-sitter 做 symbol-level context
- 召回相关测试文件、配置文件、接口调用方
- 为仓库建立 embedding 索引，按文件和符号检索上下文

## 模型选择

后端实现为 OpenAI-compatible Chat Completions API，不绑定具体厂商。

推荐分层：

- 快速模型：PR 总结、文件风险初筛
- 强推理模型：权限、安全、并发、数据一致性等高风险文件深度分析
- Embedding 模型：未来用于相关代码召回
- 确定性规则：secret、SQL 破坏性变更、测试缺失等基础扫描

当前 MVP 为了方便演示，支持两种模式：

- 配置 `AI_API_KEY`：调用真实模型生成 Review
- 不配置 `AI_API_KEY`：使用本地启发式规则生成可演示结果

## 误报与漏报控制

降低误报：

- Prompt 明确要求“不要输出纯风格问题”
- 每条 finding 必须包含文件位置、严重级别、置信度和修改建议
- 低确定性问题使用 `MEDIUM/LOW confidence`
- 同一文件同一标题的 finding 会去重
- 前端只提供复制建议，暂不自动发布 GitHub 评论

降低漏报：

- 对 Controller 写操作、敏感配置、数据库迁移、调试输出、测试缺失做本地规则兜底
- 高风险关键词路径会提升整体风险关注度，例如 auth、permission、security、token、payment、migration
- AI 分析失败时不会让任务直接不可用，而是降级到规则扫描

## 数据模型

核心表：

- `review_task`：一次 PR 分析任务
- `changed_file`：PR 中的变更文件和 patch
- `review_finding`：AI 或规则生成的 Review 建议

finding 设计字段：

- `severity`：P0/P1/P2/P3
- `confidence`：LOW/MEDIUM/HIGH
- `category`：SECURITY/DATA/STABILITY/TEST/COMPATIBILITY/MAINTAINABILITY
- `description`：为什么这是问题
- `suggestion`：如何修改

## 响应速度

MVP 的速度控制策略：

- 后端异步任务，不阻塞用户页面
- 前端轮询任务状态
- 上下文字符数通过 `AI_MAX_CONTEXT_CHARS` 限制
- 当前只调用一次 AI 分析，后续可拆成“文件初筛 + 高风险文件深度分析”

## 未来扩展

- GitHub App 安装模式
- 一键发布 GitHub Review Comment
- 接入 Semgrep、Checkstyle、SpotBugs、Gitleaks
- 支持 GitLab / Bitbucket
- 支持团队自定义 Review 规则
- 支持历史 PR 评论风格学习
- 支持 CI Check Run
- 支持本地仓库扫描
- 支持按模块 owner 自动分派 Review 建议
