package com.example.labequipmentborrowingsystem.overdue.scheduler;

import com.example.labequipmentborrowingsystem.overdue.service.OverdueService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 逾期提醒定时任务调度（系统设计文档 2.5）。
 * overdueCheck 每日 00:10 扫描，overdueReminder 每日 09:00 推送。
 */
@Component
public class OverdueScheduler {

    private final OverdueService overdueService;

    public OverdueScheduler(OverdueService overdueService) {
        this.overdueService = overdueService;
    }

    /** 每日 00:10：临期/逾期检测与标记，生成提醒记录（防刷：同单同日仅一条） */
    @Scheduled(cron = "0 10 0 * * *")
    public void overdueCheck() {
        overdueService.dailyOverdueCheck();
    }

    /** 每日 09:00：将当日提醒记录推送站内消息，逾期同时通知管理员催还 */
    @Scheduled(cron = "0 0 9 * * *")
    public void overdueReminder() {
        overdueService.dailyPushReminders();
    }
}