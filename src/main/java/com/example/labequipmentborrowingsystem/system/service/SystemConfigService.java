package com.example.labequipmentborrowingsystem.system.service;

import com.example.labequipmentborrowingsystem.common.constant.ConfigKeys;
import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.credit.service.CreditService;
import com.example.labequipmentborrowingsystem.system.entity.SystemConfig;
import com.example.labequipmentborrowingsystem.system.repository.SystemConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 系统参数配置服务（M10）。
 * 对外返回 camelCase 键，与接口设计文档 4.9 保持一致；落库为 snake_case 配置键（ConfigKeys）。
 */
@Service
public class SystemConfigService {

    /** 敏感键列表返回的掩码占位符 */
    private static final String MASKED = "****";

    /** camelCase（接口展示）→ snake_case（库表配置键）映射，与 db/02_init_data.sql 种子数据对齐 */
    private static final Map<String, String> ALIASES = new LinkedHashMap<>();

    /** 敏感配置键：列表只返回掩码，不回读明文；更新时掩码值视为未修改 */
    private static final Set<String> SECRET_KEYS = Set.of(ConfigKeys.AI_API_KEY);

    /** 配置默认值兜底：数据库无值或未配置时返回，避免前端空值覆盖 */
    private static final Map<String, String> DEFAULTS = Map.ofEntries(
            Map.entry(ConfigKeys.AI_ENABLED, "false"),
            Map.entry(ConfigKeys.AI_BASE_URL, "https://api.deepseek.com/v1"),
            Map.entry(ConfigKeys.AI_MODEL, "deepseek-chat"),
            Map.entry(ConfigKeys.AI_AUTO_APPROVE_ENABLED, "false"),
            Map.entry(ConfigKeys.AI_AUTO_APPROVE_MINUTES, "30"),
            Map.entry(ConfigKeys.CREDIT_FULL_SCORE, String.valueOf(CreditService.DEFAULT_FULL_SCORE)),
            Map.entry(ConfigKeys.CREDIT_DEDUCT_PER_OVERDUE, String.valueOf(CreditService.DEFAULT_DEDUCT_PER_OVERDUE)),
            Map.entry(ConfigKeys.CREDIT_DEDUCT_MISMATCH, String.valueOf(CreditService.DEFAULT_DEDUCT_MISMATCH)),
            Map.entry(ConfigKeys.CREDIT_DEDUCT_DAMAGE, String.valueOf(CreditService.DEFAULT_DEDUCT_DAMAGE)),
            Map.entry(ConfigKeys.CREDIT_DEDUCT_LOST, String.valueOf(CreditService.DEFAULT_DEDUCT_LOST)),
            Map.entry(ConfigKeys.CREDIT_RESTORE_DAYS, String.valueOf(CreditService.DEFAULT_RESTORE_DAYS)),
            Map.entry(ConfigKeys.URGENT_VERIFY_MIN_CREDIT, "80"),
            Map.entry(ConfigKeys.URGENT_VERIFY_RETURNER_MIN_CREDIT, "80")
    );

    static {
        ALIASES.put("remindDays", ConfigKeys.REMIND_DAYS);
        ALIASES.put("maxBorrowDays", ConfigKeys.MAX_BORROW_DAYS);
        ALIASES.put("maxBorrowCount", ConfigKeys.MAX_BORROW_COUNT);
        ALIASES.put("overdueDailyFee", ConfigKeys.OVERDUE_DAILY_FEE);
        ALIASES.put("defaultRole", ConfigKeys.DEFAULT_ROLE);
        ALIASES.put("mailEnabled", ConfigKeys.MAIL_ENABLED);
        ALIASES.put("overdueCheckTime", ConfigKeys.OVERDUE_CHECK_TIME);
        ALIASES.put("aiEnabled", ConfigKeys.AI_ENABLED);
        ALIASES.put("aiBaseUrl", ConfigKeys.AI_BASE_URL);
        ALIASES.put("aiModel", ConfigKeys.AI_MODEL);
        ALIASES.put("aiApiKey", ConfigKeys.AI_API_KEY);
        ALIASES.put("aiAutoApproveEnabled", ConfigKeys.AI_AUTO_APPROVE_ENABLED);
        ALIASES.put("aiAutoApproveMinutes", ConfigKeys.AI_AUTO_APPROVE_MINUTES);
        ALIASES.put("creditFullScore", ConfigKeys.CREDIT_FULL_SCORE);
        ALIASES.put("creditDeductPerOverdue", ConfigKeys.CREDIT_DEDUCT_PER_OVERDUE);
        ALIASES.put("creditDeductMismatch", ConfigKeys.CREDIT_DEDUCT_MISMATCH);
        ALIASES.put("creditDeductDamage", ConfigKeys.CREDIT_DEDUCT_DAMAGE);
        ALIASES.put("creditDeductLost", ConfigKeys.CREDIT_DEDUCT_LOST);
        ALIASES.put("creditRestoreDays", ConfigKeys.CREDIT_RESTORE_DAYS);
        ALIASES.put("urgentVerifyMinCredit", ConfigKeys.URGENT_VERIFY_MIN_CREDIT);
        ALIASES.put("urgentVerifyReturnerMinCredit", ConfigKeys.URGENT_VERIFY_RETURNER_MIN_CREDIT);
    }

    private final SystemConfigRepository configRepository;

    public SystemConfigService(SystemConfigRepository configRepository) {
        this.configRepository = configRepository;
    }

    /** GET /api/admin/configs —— 参数列表 */
    public Map<String, Object> listConfigs() {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : ALIASES.entrySet()) {
            String configKey = entry.getValue();
            result.put(entry.getKey(),
                    SECRET_KEYS.contains(configKey) ? MASKED : getString(configKey, DEFAULTS.get(configKey)));
        }
        return result;
    }

    /** PUT /api/admin/configs —— 更新参数（仅允许已定义的配置键） */
    @Transactional
    public void updateConfigs(Map<String, Object> body) {
        Object raw = body == null ? null : body.get("configs");
        if (!(raw instanceof Map<?, ?> configs) || configs.isEmpty()) {
            throw new BizException(4000, "缺少 configs 参数");
        }
        for (Map.Entry<?, ?> entry : configs.entrySet()) {
            String alias = String.valueOf(entry.getKey());
            String configKey = ALIASES.get(alias);
            if (configKey == null) {
                throw new BizException(1501, "配置键不存在: " + alias);
            }
            String value = entry.getValue() == null ? "" : entry.getValue().toString();
            // 敏感键：掩码或空值视为未修改，跳过更新，避免覆盖已保存的密钥
            if (SECRET_KEYS.contains(configKey) && (value.isBlank() || MASKED.equals(value))) {
                continue;
            }
            save(configKey, value);
        }
    }

    /** 新增或更新配置项（upsert） */
    @Transactional
    public void save(String configKey, String value) {
        SystemConfig config = configRepository.findByConfigKey(configKey).orElseGet(SystemConfig::new);
        config.setConfigKey(configKey);
        config.setConfigValue(value);
        configRepository.save(config);
    }

    public String getString(String configKey) {
        return getString(configKey, null);
    }

    public String getString(String configKey, String defaultValue) {
        return configRepository.findByConfigKey(configKey).map(SystemConfig::getConfigValue).orElse(defaultValue);
    }

    public int getInt(String configKey, int defaultValue) {
        String value = getString(configKey);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public boolean getBool(String configKey, boolean defaultValue) {
        String value = getString(configKey);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }
}