package com.example.prreview.service;

import com.example.prreview.config.AppProperties;
import com.example.prreview.entity.ChangedFile;
import com.example.prreview.enums.Confidence;
import com.example.prreview.enums.RiskLevel;
import com.example.prreview.enums.Severity;
import com.example.prreview.model.AiReviewResult;
import com.example.prreview.model.FindingDraft;
import com.example.prreview.model.PullRequestContext;
import com.example.prreview.util.PatchLineLocator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class AiReviewService {

    private final AppProperties appProperties;
    private final ContextBuildService contextBuildService;
    private final ObjectMapper objectMapper;
    private final RestClient.Builder restClientBuilder;

    public AiReviewService(AppProperties appProperties,
                           ContextBuildService contextBuildService,
                           ObjectMapper objectMapper,
                           RestClient.Builder restClientBuilder) {
        this.appProperties = appProperties;
        this.contextBuildService = contextBuildService;
        this.objectMapper = objectMapper;
        this.restClientBuilder = restClientBuilder;
    }

    public AiReviewResult analyze(PullRequestContext context) {
        if (appProperties.getAi().getApiKey() == null || appProperties.getAi().getApiKey().isBlank()) {
            return analyzeWithHeuristics(context, "未配置 AI_API_KEY，当前结果由本地启发式规则生成。");
        }

        try {
            return analyzeWithModel(context);
        } catch (Exception ex) {
            return analyzeWithHeuristics(context, "AI 调用失败，已降级为本地启发式规则：" + ex.getMessage());
        }
    }

    private AiReviewResult analyzeWithModel(PullRequestContext context) throws Exception {
        RestClient restClient = restClientBuilder
                .baseUrl(appProperties.getAi().getBaseUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + appProperties.getAi().getApiKey())
                .build();

        String systemPrompt = """
                你是一个严谨的 AI 代码评审助手。你的目标不是挑风格问题，而是帮助 Reviewer 快速理解 PR，并找出有证据的真实风险。
                规则：
                1. 只基于输入的 PR diff 和上下文判断，不要编造仓库中不存在的信息。
                2. 优先发现安全、权限、数据一致性、异常处理、兼容性、测试缺失等问题。
                3. 不确定的问题降低 confidence，不要输出夸张结论。
                4. 每条 finding 必须能对应到文件；lineNumber 不确定时可以为 null。
                5. 只输出 JSON，不要输出 Markdown。
                JSON schema:
                {
                  "summary": "中文总结，说明 PR 做了什么、影响范围和 Review 重点",
                  "riskLevel": "LOW|MEDIUM|HIGH",
                  "findings": [
                    {
                      "filePath": "path/to/file",
                      "lineNumber": 12,
                      "severity": "P0|P1|P2|P3",
                      "confidence": "LOW|MEDIUM|HIGH",
                      "category": "SECURITY|DATA|STABILITY|TEST|COMPATIBILITY|MAINTAINABILITY",
                      "title": "简短标题",
                      "description": "说明为什么这是问题",
                      "suggestion": "给出可执行修改建议"
                    }
                  ]
                }
                """;

        String userPrompt = contextBuildService.buildPromptContext(context);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", appProperties.getAi().getModel());
        body.put("temperature", 0.2);
        body.put("max_tokens", 2600);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));

        JsonNode response = restClient.post()
                .uri("/chat/completions")
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (response == null || response.path("choices").isEmpty()) {
            throw new IllegalStateException("AI response is empty.");
        }

        String content = response.path("choices").get(0).path("message").path("content").asText();
        return parseModelJson(stripJsonFence(content), context);
    }

    private AiReviewResult parseModelJson(String json, PullRequestContext context) throws Exception {
        JsonNode root = objectMapper.readTree(json);
        String summary = root.path("summary").asText("AI 已完成分析，但没有返回总结。");
        RiskLevel riskLevel = parseRisk(root.path("riskLevel").asText("MEDIUM"));

        List<FindingDraft> findings = new ArrayList<>();
        JsonNode findingNodes = root.path("findings");
        if (findingNodes.isArray()) {
            for (JsonNode node : findingNodes) {
                String filePath = node.path("filePath").asText("");
                if (filePath.isBlank()) {
                    continue;
                }
                Integer lineNumber = node.hasNonNull("lineNumber") ? node.path("lineNumber").asInt() : null;
                findings.add(new FindingDraft(
                        filePath,
                        lineNumber,
                        parseSeverity(node.path("severity").asText("P2")),
                        parseConfidence(node.path("confidence").asText("MEDIUM")),
                        node.path("category").asText("MAINTAINABILITY"),
                        node.path("title").asText("Review 建议"),
                        node.path("description").asText("AI 发现该处可能存在风险。"),
                        node.path("suggestion").asText("建议结合业务上下文确认并补充必要处理。")
                ));
            }
        }

        if (findings.isEmpty()) {
            return analyzeWithHeuristics(context, summary + "\n\nAI 未返回具体 finding，已补充本地风险扫描。");
        }
        return new AiReviewResult(summary, riskLevel, deduplicate(findings));
    }

    private AiReviewResult analyzeWithHeuristics(PullRequestContext context, String prefix) {
        List<FindingDraft> findings = new ArrayList<>();
        boolean hasSourceChange = false;
        boolean hasTestChange = false;
        RiskLevel overallRisk = RiskLevel.LOW;

        for (ChangedFile file : context.files()) {
            String path = file.getFilePath() == null ? "" : file.getFilePath();
            String lowerPath = path.toLowerCase(Locale.ROOT);
            String patch = file.getPatch() == null ? "" : file.getPatch();
            String lowerPatch = patch.toLowerCase(Locale.ROOT);

            if (isSourceFile(lowerPath)) {
                hasSourceChange = true;
            }
            if (isTestFile(lowerPath)) {
                hasTestChange = true;
            }

            if (isHighRiskPath(lowerPath)) {
                overallRisk = max(overallRisk, RiskLevel.MEDIUM);
            }

            if (lowerPath.contains("controller") && containsAny(lowerPatch, "@postmapping", "@putmapping", "@deletemapping")
                    && !containsAny(lowerPatch, "preauthorize", "hasrole", "hasauthority", "permission", "securitycontext", "authentication")) {
                findings.add(new FindingDraft(
                        path,
                        PatchLineLocator.findFirstAddedLine(patch, "@PostMapping", "@PutMapping", "@DeleteMapping"),
                        Severity.P1,
                        Confidence.MEDIUM,
                        "SECURITY",
                        "接口变更可能缺少权限校验",
                        "该 Controller 新增或修改了写操作接口，但 diff 中没有明显的权限校验信号。若接口可被普通用户访问，可能导致越权修改。",
                        "建议确认该接口是否由全局拦截器保护；如果不是，请在方法或服务层补充明确的角色/权限校验。"
                ));
                overallRisk = max(overallRisk, RiskLevel.HIGH);
            }

            if (containsAny(lowerPatch, "password", "secret", "apikey", "api_key", "token")
                    && containsAny(lowerPath, ".yml", ".yaml", ".properties", ".env", "config")) {
                findings.add(new FindingDraft(
                        path,
                        PatchLineLocator.findFirstAddedLine(patch, "password", "secret", "apiKey", "api_key", "token"),
                        Severity.P1,
                        Confidence.HIGH,
                        "SECURITY",
                        "配置变更中出现敏感字段",
                        "配置类文件中出现密码、密钥或 token 相关变更。若提交了真实值，会带来凭证泄露风险。",
                        "建议确认仅提交占位符或环境变量引用，并将真实密钥放入部署环境的安全配置中。"
                ));
                overallRisk = max(overallRisk, RiskLevel.HIGH);
            }

            if (containsAny(lowerPath, "migration", ".sql") && containsAny(lowerPatch, "drop table", "drop column", "truncate", "alter table")) {
                findings.add(new FindingDraft(
                        path,
                        PatchLineLocator.findFirstAddedLine(patch, "DROP", "ALTER", "TRUNCATE"),
                        Severity.P1,
                        Confidence.MEDIUM,
                        "DATA",
                        "数据库结构变更需要兼容性确认",
                        "该 PR 包含表结构或数据破坏性操作，可能影响已有数据、回滚能力或灰度发布兼容性。",
                        "建议补充迁移前后兼容策略、回滚方案，并确认线上数据备份与发布顺序。"
                ));
                overallRisk = max(overallRisk, RiskLevel.HIGH);
            }

            if (containsAny(lowerPatch, "system.out.println", "console.log", "debugger")) {
                findings.add(new FindingDraft(
                        path,
                        PatchLineLocator.findFirstAddedLine(patch, "System.out.println", "console.log", "debugger"),
                        Severity.P3,
                        Confidence.HIGH,
                        "MAINTAINABILITY",
                        "调试输出可能遗留在业务代码中",
                        "diff 中出现调试输出或断点语句，容易污染日志或影响前端运行。",
                        "建议删除临时调试语句，必要日志请使用项目统一日志框架并控制级别。"
                ));
                overallRisk = max(overallRisk, RiskLevel.MEDIUM);
            }

            if (containsAny(lowerPatch, "todo", "fixme")) {
                findings.add(new FindingDraft(
                        path,
                        PatchLineLocator.findFirstAddedLine(patch, "TODO", "FIXME"),
                        Severity.P3,
                        Confidence.MEDIUM,
                        "MAINTAINABILITY",
                        "新增 TODO/FIXME 需要明确后续处理",
                        "PR 中新增了未完成标记。如果它影响本次功能闭环，合并后可能留下隐性缺口。",
                        "建议确认 TODO/FIXME 是否阻塞当前 PR；若不阻塞，请补充 issue 编号或后续计划。"
                ));
            }
        }

        if (hasSourceChange && !hasTestChange) {
            findings.add(new FindingDraft(
                    null,
                    null,
                    Severity.P2,
                    Confidence.MEDIUM,
                    "TEST",
                    "源代码变更缺少测试文件同步修改",
                    "本 PR 修改了业务源代码，但没有看到测试文件变更。核心逻辑、权限分支或异常分支可能缺少回归保障。",
                    "建议至少为主要新增逻辑补充单元测试或接口测试，并覆盖失败分支。"
            ));
            overallRisk = max(overallRisk, RiskLevel.MEDIUM);
        }

        String summary = prefix + "\n\n"
                + "本 PR 修改了 " + context.files().size() + " 个文件，新增 "
                + value(context.task().getAdditions()) + " 行、删除 "
                + value(context.task().getDeletions()) + " 行。"
                + "建议优先关注权限、配置、数据库迁移和测试覆盖变化。";

        return new AiReviewResult(summary, findings.isEmpty() ? overallRisk : max(overallRisk, riskFromFindings(findings)), deduplicate(findings));
    }

    private List<FindingDraft> deduplicate(List<FindingDraft> findings) {
        Set<String> seen = new LinkedHashSet<>();
        List<FindingDraft> result = new ArrayList<>();
        for (FindingDraft finding : findings) {
            String key = (finding.filePath() == null ? "" : finding.filePath()) + "|" + finding.title();
            if (seen.add(key)) {
                result.add(finding);
            }
        }
        return result;
    }

    private String stripJsonFence(String content) {
        String text = content == null ? "" : content.trim();
        if (text.startsWith("```json")) {
            text = text.substring("```json".length()).trim();
        } else if (text.startsWith("```")) {
            text = text.substring("```".length()).trim();
        }
        if (text.endsWith("```")) {
            text = text.substring(0, text.length() - 3).trim();
        }
        return text;
    }

    private RiskLevel parseRisk(String value) {
        try {
            return RiskLevel.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ignored) {
            return RiskLevel.MEDIUM;
        }
    }

    private Severity parseSeverity(String value) {
        try {
            return Severity.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ignored) {
            return Severity.P2;
        }
    }

    private Confidence parseConfidence(String value) {
        try {
            return Confidence.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ignored) {
            return Confidence.MEDIUM;
        }
    }

    private boolean isSourceFile(String path) {
        return path.endsWith(".java") || path.endsWith(".kt") || path.endsWith(".ts")
                || path.endsWith(".tsx") || path.endsWith(".js") || path.endsWith(".vue")
                || path.endsWith(".py") || path.endsWith(".go");
    }

    private boolean isTestFile(String path) {
        return path.contains("/test/") || path.contains("__tests__") || path.endsWith(".spec.ts")
                || path.endsWith(".test.ts") || path.endsWith(".spec.js") || path.endsWith(".test.js");
    }

    private boolean isHighRiskPath(String path) {
        return containsAny(path, "auth", "permission", "security", "token", "role", "payment", "migration", "sql", "config");
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private RiskLevel riskFromFindings(List<FindingDraft> findings) {
        RiskLevel risk = RiskLevel.LOW;
        for (FindingDraft finding : findings) {
            if (finding.severity() == Severity.P0 || finding.severity() == Severity.P1) {
                risk = max(risk, RiskLevel.HIGH);
            } else if (finding.severity() == Severity.P2) {
                risk = max(risk, RiskLevel.MEDIUM);
            }
        }
        return risk;
    }

    private RiskLevel max(RiskLevel left, RiskLevel right) {
        return left.ordinal() >= right.ordinal() ? left : right;
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }
}
