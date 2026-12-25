package com.example.labequipmentborrowingsystem.common.constant;

/**
 * 系统参数配置键常量（与 t_system_config 配置键、接口设计文档 4.9 保持对齐）。
 */
public final class ConfigKeys {

    public static final String REMIND_DAYS = "remind_days";
    public static final String MAX_BORROW_DAYS = "max_borrow_days";
    public static final String MAX_BORROW_COUNT = "max_borrow_count";
    public static final String OVERDUE_DAILY_FEE = "overdue_daily_fee";
    public static final String DEFAULT_ROLE = "default_role";
    public static final String MAIL_ENABLED = "mail_enabled";
    public static final String OVERDUE_CHECK_TIME = "overdue_check_time";
    public static final String AI_ENABLED = "ai_enabled";
    public static final String AI_BASE_URL = "ai_base_url";
    public static final String AI_MODEL = "ai_model";
    public static final String AI_API_KEY = "ai_api_key";
    public static final String AI_AUTO_APPROVE_ENABLED = "ai_auto_approve_enabled";
    public static final String AI_AUTO_APPROVE_MINUTES = "ai_auto_approve_minutes";
    public static final String CREDIT_FULL_SCORE = "credit_full_score";
    public static final String CREDIT_DEDUCT_PER_OVERDUE = "credit_deduct_per_overdue";
    public static final String CREDIT_DEDUCT_MISMATCH = "credit_deduct_mismatch";
    public static final String CREDIT_DEDUCT_DAMAGE = "credit_deduct_damage";
    public static final String CREDIT_DEDUCT_LOST = "credit_deduct_lost";
    public static final String CREDIT_RESTORE_DAYS = "credit_restore_days";
    public static final String URGENT_VERIFY_MIN_CREDIT = "urgent_verify_min_credit";
    public static final String URGENT_VERIFY_RETURNER_MIN_CREDIT = "urgent_verify_returner_min_credit";

    private ConfigKeys() {
    }
}