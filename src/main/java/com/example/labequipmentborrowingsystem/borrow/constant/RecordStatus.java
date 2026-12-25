package com.example.labequipmentborrowingsystem.borrow.constant;

public final class RecordStatus {

    public static final String BORROWING = "BORROWING";
    public static final String RETURN_VERIFY_PENDING = "RETURN_VERIFY_PENDING";
    public static final String RETURNED = "RETURNED";
    public static final String ABNORMAL = "ABNORMAL";

    public static final String VERIFY_OK = "OK";
    public static final String VERIFY_DAMAGE = "DAMAGE";
    public static final String VERIFY_LOST = "LOST";

    /** 验核来源：URGENT_AI 急用申请 AI 自动归还借出；MANUAL 人工验核 */
    public static final String VERIFY_SOURCE_URGENT_AI = "URGENT_AI";
    public static final String VERIFY_SOURCE_MANUAL = "MANUAL";

    private RecordStatus() {
    }
}