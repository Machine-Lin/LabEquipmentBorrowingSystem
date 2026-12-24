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

    private ConfigKeys() {
    }
}