package com.example.labequipmentborrowingsystem.ai.service;

import com.example.labequipmentborrowingsystem.common.constant.ConfigKeys;
import com.example.labequipmentborrowingsystem.system.service.SystemConfigService;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 智能审批建议服务（独立模块，对应《系统设计文档》3.5 扩展点）。
 * 安全要求：API 密钥仅存于 t_system_config 参数表，后端内网调用；
 * 不写死在前端、Java 源码或配置文件中；对外列表接口仅返回掩码。
 */
@Service
public class AiApprovalService {

    private static final String DEFAULT_BASE_URL = "https://api.deepseek.com/v1";
    private static final String DEFAULT_MODEL = "deepseek-chat";

    private static final String SYSTEM_PROMPT =
            "你是高校实验室设备借用系统的审批辅助助手。"
            + "请依据申请人历史信用分、逾期记录、设备当前占用情况与借用申请内容，"
            + "输出审批建议（建议通过 / 谨慎通过 / 建议驳回）并列出关键风险点。"
            + "回答使用简洁中文，不超过200字，分点列出，不要编造未知信息。";

    private static final String OPINION_SYSTEM_PROMPT =
            "你是高校实验室设备借用系统的审批辅助助手。"
            + "请根据给定的 AI 审批建议，提炼并生成一段审批意见，供审批人直接填写到审批意见栏。"
            + "要求：不要照搬原建议，需结合建议结论重新组织语言；"
            + "使用简洁中文，60字以内，单段成文；"
            + "不使用任何 Markdown 符号（如 **、#、-、*、数字编号等），"
            + "直接输出审批意见正文，不要输出额外说明或标题。";

    private final SystemConfigService configService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public AiApprovalService(SystemConfigService configService) {
        this.configService = configService;
    }

    /** AI 智能审批建议是否启用（由系统参数 ai_enabled 控制） */
    public boolean isEnabled() {
        return configService.getBool(ConfigKeys.AI_ENABLED, false);
    }

    /**
     * 生成审批建议。
     * 优先调用大模型；未配置密钥或调用失败时，降级为本地规则评估，保证功能可用。
     */
    public String generateSuggestion(Map<String, Object> context) {
        String apiKey = configService.getString(ConfigKeys.AI_API_KEY);
        if (apiKey == null || apiKey.isBlank()) {
            return localRule(context) + "\n（未配置 AI 密钥，已使用本地规则评估）";
        }
        String baseUrl = configService.getString(ConfigKeys.AI_BASE_URL, DEFAULT_BASE_URL);
        String model = configService.getString(ConfigKeys.AI_MODEL, DEFAULT_MODEL);
        try {
            return callAi(baseUrl, apiKey, model, SYSTEM_PROMPT, buildUserPrompt(context));
        } catch (Exception e) {
            return localRule(context) + "\n（AI 调用失败，已降级为本地规则评估）";
        }
    }

    /**
     * 基于已生成的 AI 审批建议，生成可直接填写的审批意见。
     * 优先调用大模型；未配置密钥或调用失败时，降级为本地清洗，保证功能可用。
     */
    public String generateOpinion(String suggestion) {
        String apiKey = configService.getString(ConfigKeys.AI_API_KEY);
        if (apiKey == null || apiKey.isBlank()) {
            return localOpinion(suggestion);
        }
        String baseUrl = configService.getString(ConfigKeys.AI_BASE_URL, DEFAULT_BASE_URL);
        String model = configService.getString(ConfigKeys.AI_MODEL, DEFAULT_MODEL);
        try {
            return callAi(baseUrl, apiKey, model, OPINION_SYSTEM_PROMPT, buildOpinionPrompt(suggestion));
        } catch (Exception e) {
            return localOpinion(suggestion);
        }
    }

    private String callAi(String baseUrl, String apiKey, String model, String systemPrompt, String userPrompt) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userPrompt));
        body.put("messages", messages);
        body.put("temperature", 0.3);
        body.put("stream", false);

        String endpoint = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint + "/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .timeout(Duration.ofSeconds(60))
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("AI 接口返回状态码 " + response.statusCode());
        }
        JsonNode root = objectMapper.readTree(response.body());
        return root.get("choices").get(0).get("message").get("content").asString();
    }

    private String buildUserPrompt(Map<String, Object> ctx) {
        return "请评估以下借用申请并给出审批建议：\n"
                + "- 申请编号：" + str(ctx.get("applicationNo")) + "\n"
                + "- 申请人：" + str(ctx.get("userName")) + "\n"
                + "- 申请人信用分：" + str(ctx.get("creditScore")) + "\n"
                + "- 申请人历史逾期次数：" + str(ctx.get("overdueCount")) + "\n"
                + "- 申请人历史借用次数：" + str(ctx.get("borrowCount")) + "\n"
                + "- 设备名称：" + str(ctx.get("equipmentName")) + "\n"
                + "- 设备状态：" + str(ctx.get("equipmentStatus")) + "\n"
                + "- 设备可用库存：" + str(ctx.get("availableQuantity")) + "\n"
                + "- 申请借用数量：" + str(ctx.get("borrowQuantity")) + "\n"
                + "- 用途说明：" + str(ctx.get("purpose")) + "\n"
                + "- 预计借用时间：" + str(ctx.get("expectStartTime")) + " 至 " + str(ctx.get("expectEndTime"));
    }

    private String buildOpinionPrompt(String suggestion) {
        return "请基于以下 AI 审批建议生成审批意见：\n" + (suggestion == null ? "" : suggestion);
    }

    /** 本地降级：清洗建议中的 Markdown 符号，截取为简短可直接填写的审批意见 */
    private String localOpinion(String suggestion) {
        if (suggestion == null || suggestion.isBlank()) {
            return "";
        }
        String cleaned = suggestion
                .replace("**", "")
                .replace("#", "")
                .replace("*", "")
                .trim();
        if (cleaned.length() > 60) {
            cleaned = cleaned.substring(0, 60);
        }
        return cleaned;
    }

    /**
     * 自动审批评估：生成 AI 审批建议，并基于确定性规则（信用分、逾期记录、库存）
     * 判定是否「评估正常」。返回 normal=true 时方可自动审批通过。
     * 说明：AI 大模型仅用于生成建议文本，通过/驳回的裁决由规则引擎兜底，
     * 避免大模型输出不稳定导致误审批。
     */
    public Map<String, Object> autoEvaluate(Map<String, Object> ctx) {
        String suggestion = generateSuggestion(ctx);
        List<String> risks = detectRisks(ctx);
        int creditScore = intOf(ctx.get("creditScore"), 100);
        long overdueCount = longOf(ctx.get("overdueCount"), 0);
        int available = intOf(ctx.get("availableQuantity"), 0);
        int borrowQuantity = intOf(ctx.get("borrowQuantity"), 1);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("suggestion", suggestion);
        result.put("normal", risks.isEmpty());
        result.put("reason", risks.isEmpty()
                ? "评估正常：信用分 " + creditScore + "、无逾期记录（" + overdueCount + " 次）、库存充足（可用 "
                        + available + " 件，申请 " + borrowQuantity + " 件）"
                : String.join("；", risks));
        return result;
    }

    /** 本地规则降级：基于信用分、逾期记录、库存情况给出基础建议 */
    private String localRule(Map<String, Object> ctx) {
        int available = intOf(ctx.get("availableQuantity"), 0);
        List<String> risks = detectRisks(ctx);

        StringBuilder sb = new StringBuilder();
        if (risks.isEmpty()) {
            sb.append("建议通过：申请人信用良好、无逾期记录，设备可用库存充足（")
                    .append(available).append(" 件），未发现明显风险。");
        } else {
            sb.append("建议谨慎审批或驳回，存在以下风险：");
            for (int i = 0; i < risks.size(); i++) {
                sb.append("\n").append(i + 1).append(". ").append(risks.get(i));
            }
            sb.append("\n请结合实际情况人工复核后决定。");
        }
        return sb.toString();
    }

    /** 风险项检测：信用分、逾期记录、库存是否满足自动审批条件 */
    private List<String> detectRisks(Map<String, Object> ctx) {
        int creditScore = intOf(ctx.get("creditScore"), 100);
        long overdueCount = longOf(ctx.get("overdueCount"), 0);
        int available = intOf(ctx.get("availableQuantity"), 0);
        int borrowQuantity = intOf(ctx.get("borrowQuantity"), 1);

        List<String> risks = new ArrayList<>();
        if (overdueCount > 0) {
            risks.add("申请人存在 " + overdueCount + " 次逾期记录");
        }
        if (creditScore < 80) {
            risks.add("申请人信用分偏低（" + creditScore + " 分）");
        }
        if (available < borrowQuantity) {
            risks.add("设备可用库存不足（可用 " + available + "，申请 " + borrowQuantity + "）");
        }
        return risks;
    }

    private static String str(Object value) {
        return value == null ? "未知" : value.toString();
    }

    private static int intOf(Object value, int defaultValue) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(value.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultValue;
    }

    private static long longOf(Object value, long defaultValue) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultValue;
    }
}