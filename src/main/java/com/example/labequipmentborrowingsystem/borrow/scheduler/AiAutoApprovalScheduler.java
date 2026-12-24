package com.example.labequipmentborrowingsystem.borrow.scheduler;

import com.example.labequipmentborrowingsystem.ai.service.AiApprovalService;
import com.example.labequipmentborrowingsystem.borrow.constant.ApplicationStatus;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowApplication;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowApplicationRepository;
import com.example.labequipmentborrowingsystem.borrow.service.BorrowApplicationService;
import com.example.labequipmentborrowingsystem.common.constant.ConfigKeys;
import com.example.labequipmentborrowingsystem.common.constant.OperationType;
import com.example.labequipmentborrowingsystem.system.service.OperationLogService;
import com.example.labequipmentborrowingsystem.system.service.SystemConfigService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * AI 自动审批定时任务（系统设计文档 3.5 扩展点）。
 * 每分钟扫描「待审批 + 距预计开始时间 N 分钟内（默认30）+ 尚未被 AI 评估」的申请，
 * 逐单独立事务评估；评估正常自动审批通过，异常逐单留痕，不影响其他申请。
 */
@Component
public class AiAutoApprovalScheduler {

    private final BorrowApplicationService applicationService;
    private final BorrowApplicationRepository applicationRepository;
    private final SystemConfigService configService;
    private final AiApprovalService aiApprovalService;
    private final OperationLogService logService;

    public AiAutoApprovalScheduler(BorrowApplicationService applicationService,
                                   BorrowApplicationRepository applicationRepository,
                                   SystemConfigService configService,
                                   AiApprovalService aiApprovalService,
                                   OperationLogService logService) {
        this.applicationService = applicationService;
        this.applicationRepository = applicationRepository;
        this.configService = configService;
        this.aiApprovalService = aiApprovalService;
        this.logService = logService;
    }

    /** 每分钟扫描一次临期急用待审批申请，触发 AI 自动审批 */
    @Scheduled(cron = "0 * * * * *")
    public void autoApproveUrgentApplications() {
        if (!configService.getBool(ConfigKeys.AI_AUTO_APPROVE_ENABLED, false)) {
            return;
        }
        if (!aiApprovalService.isEnabled()) {
            return;
        }
        int minutes = configService.getInt(ConfigKeys.AI_AUTO_APPROVE_MINUTES, 30);
        LocalDateTime now = LocalDateTime.now();
        // 距预计开始时间 ≤ N 分钟（含已到开始时间/已逾期仍未审批的急用申请）
        List<BorrowApplication> pending = applicationRepository.findByStatusAndExpectStartTimeLessThanEqual(
                ApplicationStatus.PENDING, now.plusMinutes(minutes));
        for (BorrowApplication application : pending) {
            // 已执行过自动评估的申请跳过，避免重复调用大模型与日志刷屏
            if (application.getAutoEvaluateTime() != null) {
                continue;
            }
            try {
                applicationService.autoApproveOne(application.getId());
            } catch (Exception e) {
                logService.record(OperationLogService.SYSTEM_USER_ID, OperationType.AI_APPROVE,
                        "BORROW_APPLICATION", application.getId(),
                        "AI 自动审批失败：" + e.getMessage());
            }
        }
    }
}