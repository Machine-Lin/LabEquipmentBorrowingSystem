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

    private static final String URGENT_SYSTEM_PROMPT =
            "你是高校实验室设备借用系统的归还核验辅助助手。"
            + "设备目前全部处于「归还待核验」状态、无在库可用库存，现有一名学生发起急用借用申请。"
            + "请结合申请人的个人信息与信用分、以及设备各条归还待核验记录中归还人的信用背景与归还声明（是否破损及破损描述），"
            + "判断是否可快速核验放行，并从中推荐一台「归还人信用良好且设备完好」的记录进行释放。"
            + "要求：先给出「可放行」或「不可放行」的结论，再给出简要理由；"
            + "使用简洁中文，不超过150字，分点列出，不要编造未知信息。";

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

    /**
     * 急用归还核验：结合申请人个人信息与信用分，以及设备各条归还待核验记录中
     * 归还人的信用背景与归还声明（是否破损及破损描述），判断是否可 AI 快速核验放行。
     * 返回 pass=true 时方可从中挑选一台「归还人信用良好 + 设备完好」的记录释放，进入借用审核流程。
     * 说明：与 autoEvaluate 一致，AI 大模型仅用于生成核验意见文本，放行/拒绝由规则引擎兜底，
     * 避免大模型输出不稳定导致设备被误释放。
     */
    public Map<String, Object> verifyReturnUrgent(Map<String, Object> ctx) {
        int creditScore = intOf(ctx.get("creditScore"), 100);
        int minCredit = intOf(ctx.get("minCredit"), 80);
        int returnerMinCredit = intOf(ctx.get("returnerMinCredit"), 80);
        List<String> risks = new ArrayList<>();
        if (creditScore < minCredit) {
            risks.add("申请人信用分偏低（" + creditScore + " 分，要求不低于 " + minCredit + " 分）");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> declarations = (List<Map<String, Object>>) ctx.getOrDefault(
                "returnDeclarations", List.of());
        boolean hasEligible = declarations.stream().anyMatch(d ->
                !"DAMAGE".equals(str(d.get("returnCondition")))
                        && intOf(d.get("creditScore"), 0) >= returnerMinCredit);
        if (declarations.isEmpty()) {
            risks.add("无归还待核验记录，无法发起急用");
        } else if (!hasEligible) {
            boolean damageDeclared = declarations.stream()
                    .anyMatch(d -> "DAMAGE".equals(str(d.get("returnCondition"))));
            if (damageDeclared) {
                risks.add("归还待核验记录均申报破损，需管理员人工验核，不可 AI 放行");
            } else {
                risks.add("归还待核验记录对应的归还人信用分均未达标（要求不低于 "
                        + returnerMinCredit + " 分），不可 AI 放行");
            }
        }
        boolean pass = risks.isEmpty();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pass", pass);
        result.put("suggestion", generateUrgentSuggestion(ctx));
        result.put("reason", pass
                ? "急用核验通过：申请人信用良好（" + creditScore + " 分），存在归还人信用良好且设备完好的记录"
                : String.join("；", risks));
        return result;
    }

    /** 生成急用归还核验意见：优先大模型，未配置密钥或调用失败时降级为本地规则 */
    private String generateUrgentSuggestion(Map<String, Object> ctx) {
        String apiKey = configService.getString(ConfigKeys.AI_API_KEY);
        if (apiKey == null || apiKey.isBlank()) {
            return urgentLocalRule(ctx) + "\n（未配置 AI 密钥，已使用本地规则评估）";
        }
        String baseUrl = configService.getString(ConfigKeys.AI_BASE_URL, DEFAULT_BASE_URL);
        String model = configService.getString(ConfigKeys.AI_MODEL, DEFAULT_MODEL);
        try {
            return callAi(baseUrl, apiKey, model, URGENT_SYSTEM_PROMPT, buildUrgentPrompt(ctx));
        } catch (Exception e) {
            return urgentLocalRule(ctx) + "\n（AI 调用失败，已降级为本地规则评估）";
        }
    }

    private String buildUrgentPrompt(Map<String, Object> ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("请评估以下急用归还核验请求：\n")
                .append("- 急用申请人：").append(str(ctx.get("applicantName"))).append("\n")
                .append("- 急用申请人信用分：").append(str(ctx.get("creditScore"))).append("\n")
                .append("- 急用核验最低信用分要求：").append(str(ctx.get("minCredit"))).append("\n")
                .append("- 归还人信用分最低要求：").append(str(ctx.get("returnerMinCredit"))).append("\n")
                .append("- 设备归还待核验记录（含归还人背景与归还声明）：\n");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> declarations = (List<Map<String, Object>>) ctx.getOrDefault(
                "returnDeclarations", List.of());
        if (declarations.isEmpty()) {
            sb.append("  （无归还待核验记录）\n");
        } else {
            for (int i = 0; i < declarations.size(); i++) {
                Map<String, Object> d = declarations.get(i);
                sb.append("  ").append(i + 1).append(". 归还人：").append(str(d.get("userName")))
                        .append("（信用分 ").append(str(d.get("creditScore"))).append("）")
                        .append("；归还声明：").append(str(d.get("returnCondition")));
                String desc = str(d.get("returnConditionDesc"));
                if (!"未知".equals(desc) && !desc.isBlank()) {
                    sb.append("；破损描述：").append(desc);
                }
                sb.append("\n");
            }
        }
        sb.append("请结合申请人信用分与归还人信用背景，判断是否可 AI 快速核验放行，并从中推荐一台归还人信用良好且设备完好的记录进行释放。");
        return sb.toString();
    }

    /** 本地规则降级：基于申请人信用分、归还人信用分与归还声明给出急用核验意见 */
    private String urgentLocalRule(Map<String, Object> ctx) {
        int creditScore = intOf(ctx.get("creditScore"), 100);
        int minCredit = intOf(ctx.get("minCredit"), 80);
        int returnerMinCredit = intOf(ctx.get("returnerMinCredit"), 80);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> declarations = (List<Map<String, Object>>) ctx.getOrDefault(
                "returnDeclarations", List.of());
        if (creditScore < minCredit) {
            return "不可放行：申请人信用分 " + creditScore + " 分，低于急用核验最低要求 " + minCredit + " 分。";
        }
        boolean hasEligible = declarations.stream().anyMatch(d ->
                !"DAMAGE".equals(str(d.get("returnCondition")))
                        && intOf(d.get("creditScore"), 0) >= returnerMinCredit);
        if (!hasEligible) {
            boolean damageDeclared = declarations.stream()
                    .anyMatch(d -> "DAMAGE".equals(str(d.get("returnCondition"))));
            if (damageDeclared) {
                return "不可放行：归还待核验记录均申报破损，需管理员人工验核。";
            }
            return "不可放行：归还待核验记录对应的归还人信用分均未达到 " + returnerMinCredit + " 分。";
        }
        return "可放行：申请人信用良好，存在归还人信用良好且设备完好的记录，可快速核验释放该台设备。";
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