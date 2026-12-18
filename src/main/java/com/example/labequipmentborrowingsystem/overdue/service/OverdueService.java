package com.example.labequipmentborrowingsystem.overdue.service;

import com.example.labequipmentborrowingsystem.borrow.constant.RecordStatus;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowRecord;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowRecordRepository;
import com.example.labequipmentborrowingsystem.common.constant.ConfigKeys;
import com.example.labequipmentborrowingsystem.common.constant.MessageType;
import com.example.labequipmentborrowingsystem.common.constant.OperationType;
import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import com.example.labequipmentborrowingsystem.overdue.entity.OverdueReminder;
import com.example.labequipmentborrowingsystem.overdue.repository.OverdueReminderRepository;
import com.example.labequipmentborrowingsystem.system.repository.MessageRepository;
import com.example.labequipmentborrowingsystem.system.service.MessageService;
import com.example.labequipmentborrowingsystem.system.service.OperationLogService;
import com.example.labequipmentborrowingsystem.system.service.SystemConfigService;
import com.example.labequipmentborrowingsystem.user.entity.User;
import com.example.labequipmentborrowingsystem.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 逾期提醒服务（M07）。
 * 定时任务：逾期扫描/临期检测每日 00:10（overdueCheck）、站内消息推送每日 09:00（overdueReminder）。
 * 防刷约定：同单同日仅生成一条提醒记录（existsBy）推送时防重（同日同类型消息不重复发送）。
 */
@Service
public class OverdueService {

    public static final String REMIND_TYPE_NEAR_EXPIRY = "NEAR_EXPIRY";
    public static final String REMIND_TYPE_OVERDUE = "OVERDUE";
    public static final String REMIND_TYPE_RECALL = "RECALL";

    private static final int PARAM_ERROR_CODE = 4000;
    private static final int NOT_FOUND_CODE = 4040;
    private static final int ILLEGAL_OP_CODE = 4090;

    private final BorrowRecordRepository recordRepository;
    private final OverdueReminderRepository reminderRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final MessageService messageService;
    private final MessageRepository messageRepository;
    private final SystemConfigService configService;
    private final OperationLogService logService;

    public OverdueService(BorrowRecordRepository recordRepository,
                          OverdueReminderRepository reminderRepository,
                          EquipmentRepository equipmentRepository,
                          UserRepository userRepository,
                          MessageService messageService,
                          MessageRepository messageRepository,
                          SystemConfigService configService,
                          OperationLogService logService) {
        this.recordRepository = recordRepository;
        this.reminderRepository = reminderRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.messageService = messageService;
        this.messageRepository = messageRepository;
        this.configService = configService;
        this.logService = logService;
    }

    /** GET /api/admin/overdue/list —— 逾期汇总列表（实时计算） */
    public PageResult<Map<String, Object>> pageOverdueSummaries(Map<String, Object> query) {
        int page = ValueUtils.intOf(query, "page", 1);
        int size = ValueUtils.intOf(query, "size", 10);
        String keyword = ValueUtils.str(query, "keyword");

        LocalDateTime now = LocalDateTime.now();
        List<BorrowRecord> active = recordRepository.findByStatusIn(
                List.of(RecordStatus.BORROWING, RecordStatus.RETURN_VERIFY_PENDING));

        List<Map<String, Object>> all = new ArrayList<>();
        for (BorrowRecord record : active) {
            boolean overdue = Integer.valueOf(1).equals(record.getIsOverdue())
                    || record.getExpectReturnTime() != null && record.getExpectReturnTime().isBefore(now);
            if (!overdue) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", record.getId());
            item.put("realName", userRepository.findById(record.getUserId())
                    .map(User::getRealName).orElse(null));
            item.put("equipmentName", equipmentRepository.findById(record.getEquipmentId())
                    .map(Equipment::getName).orElse(null));
            item.put("borrowedTime", DateTimeUtil.format(record.getBorrowedTime()));
            item.put("expectReturnTime", DateTimeUtil.format(record.getExpectReturnTime()));
            item.put("overdueDays", overdueDays(record, now));
            item.put("remindCount", reminderRepository.countByBorrowRecordId(record.getId()));
            item.put("status", record.getStatus());
            all.add(item);
        }

        if (keyword != null && !keyword.isBlank()) {
            String like = keyword.toLowerCase();
            all = all.stream().filter(item -> String.valueOf(item.get("realName")).toLowerCase().contains(like)
                    || String.valueOf(item.get("equipmentName")).toLowerCase().contains(like)).toList();
        }

        int total = all.size();
        int from = Math.min(Math.max(0, page - 1) * size, total);
        int to = Math.min(from + size, total);
        return PageResult.of(all.subList(from, to), total, page, size);
    }

    /** GET /api/admin/overdue/reminders —— 提醒/催还记录 */
    public PageResult<Map<String, Object>> pageReminders(Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        Long borrowRecordId = ValueUtils.longOf(query, "borrowRecordId");
        String remindType = ValueUtils.str(query, "remindType");

        Specification<OverdueReminder> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (borrowRecordId != null) {
                predicates.add(cb.equal(root.get("borrowRecordId"), borrowRecordId));
            }
            if (remindType != null && !remindType.isBlank()) {
                predicates.add(cb.equal(root.get("remindType"), remindType));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(Math.max(0, page - 1), size, Sort.by(Sort.Direction.DESC, "remindTime"));
        Page<OverdueReminder> result = reminderRepository.findAll(spec, pageable);
        List<Map<String, Object>> list = result.getContent().stream().map(this::toMap).toList();
        return PageResult.of(list, result.getTotalElements(), page, size);
    }

    /** POST /api/admin/overdue/{recordId}/recall —— 管理员手动催还 */
    @Transactional
    public Map<String, Object> recall(Long operatorId, Long recordId, Map<String, Object> body) {
        BorrowRecord record = recordRepository.findById(recordId)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "借用记录不存在"));
        if (!RecordStatus.BORROWING.equals(record.getStatus())
                && !RecordStatus.RETURN_VERIFY_PENDING.equals(record.getStatus())) {
            throw new BizException(ILLEGAL_OP_CODE, "该记录已结清，无需催还");
        }

        String result = ValueUtils.str(body, "result", "已通知借用人尽快归还");
        OverdueReminder reminder = new OverdueReminder();
        reminder.setBorrowRecordId(recordId);
        reminder.setRemindType(REMIND_TYPE_RECALL);
        reminder.setRemindUserId(record.getUserId());
        reminder.setResult(result);
        reminder = reminderRepository.save(reminder);

        messageService.send(record.getUserId(), "催还通知",
                "设备「" + equipmentName(record.getEquipmentId()) + "」已逾期，管理员提醒您尽快归还。",
                MessageType.RECALL);
        logService.record(operatorId, OperationType.RETURN, "BORROW_RECORD", recordId, "手动催还：" + result);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", reminder.getId());
        data.put("recordId", recordId);
        return data;
    }

    /** GET /api/portal/reminders —— 我的临期/逾期提醒 */
    public List<Map<String, Object>> myReminders(Long userId) {
        int remindDays = configService.getInt(ConfigKeys.REMIND_DAYS, 1);
        LocalDateTime now = LocalDateTime.now();
        return recordRepository.findByUserIdAndStatusIn(
                        userId, List.of(RecordStatus.BORROWING, RecordStatus.RETURN_VERIFY_PENDING))
                .stream()
                .map(record -> toReminderItem(record, remindDays, now))
                .filter(item -> item != null)
                .toList();
    }

    /** 每日 00:10：逾期扫描与临期检测（生成提醒记录，防刷：同单同日仅一条） */
    @Transactional
    public void dailyOverdueCheck() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dayStart = now.toLocalDate().atStartOfDay();
        LocalDateTime dayEnd = now.toLocalDate().atTime(LocalTime.MAX);
        int remindDays = configService.getInt(ConfigKeys.REMIND_DAYS, 1);

        List<BorrowRecord> active = recordRepository.findByStatusIn(
                List.of(RecordStatus.BORROWING, RecordStatus.RETURN_VERIFY_PENDING));
        for (BorrowRecord record : active) {
            // 临期：应还日期 - 今日 = 配置的临期天数
            LocalDate dueDate = record.getExpectReturnTime().toLocalDate();
            if (dueDate.minusDays(remindDays).isEqual(now.toLocalDate())
                    && !reminderRepository.existsByBorrowRecordIdAndRemindTypeAndRemindTimeBetween(
                    record.getId(), REMIND_TYPE_NEAR_EXPIRY, dayStart, dayEnd)) {
                OverdueReminder reminder = buildReminder(record, REMIND_TYPE_NEAR_EXPIRY, null);
                reminderRepository.save(reminder);
                continue;
            }
            // 逾期：今日 > 应还日期且未归还 → 标记并每日提醒
            if (record.getExpectReturnTime().isBefore(now)) {
                if (!Integer.valueOf(1).equals(record.getIsOverdue())) {
                    record.setIsOverdue(1);
                    recordRepository.save(record);
                }
                if (!reminderRepository.existsByBorrowRecordIdAndRemindTypeAndRemindTimeBetween(
                        record.getId(), REMIND_TYPE_OVERDUE, dayStart, dayEnd)) {
                    reminderRepository.save(buildReminder(record, REMIND_TYPE_OVERDUE, null));
                }
            }
        }
    }

    /** 每日 09:00：推送提醒站内消息给借用人，逾期同时通知管理员催还 */
    @Transactional
    public void dailyPushReminders() {
        LocalDateTime dayStart = LocalDate.now().atStartOfDay();
        List<OverdueReminder> today = reminderRepository.findByRemindTimeBetween(dayStart, LocalDateTime.now());
        for (OverdueReminder reminder : today) {
            if (REMIND_TYPE_NEAR_EXPIRY.equals(reminder.getRemindType())) {
                pushMessage(reminder.getRemindUserId(), "临期提醒", "您有设备即将到期，请按时归还。",
                        MessageType.REMIND, dayStart);
            } else if (REMIND_TYPE_OVERDUE.equals(reminder.getRemindType())) {
                pushMessage(reminder.getRemindUserId(), "逾期提醒", "您有借用设备已逾期，请尽快归还以免产生费用。",
                        MessageType.OVERDUE_REMIND, dayStart);
                // 逾期同时通知管理员催还（防重：管理员当日未收到过同类通知才发送）
                userRepository.findByDeletedAndRoles_RoleCode(0, "ADMIN").forEach(admin -> {
                    long sent = messageRepository.countByReceiverIdAndMsgTypeAndCreateTimeGreaterThanEqual(
                            admin.getId(), MessageType.RECALL, dayStart);
                    if (sent == 0) {
                        messageService.send(admin.getId(), "逾期催还提醒",
                                "存在逾期未归还设备，请及时催还。", MessageType.RECALL);
                    }
                });
            }
        }
    }

    // ==================== 内部方法 ====================

    private void pushMessage(Long receiverId, String title, String content, String msgType, LocalDateTime dayStart) {
        if (receiverId == null) {
            return;
        }
        long sent = messageRepository.countByReceiverIdAndMsgTypeAndCreateTimeGreaterThanEqual(
                receiverId, msgType, dayStart);
        if (sent == 0) {
            messageService.send(receiverId, title, content, msgType);
        }
    }

    private OverdueReminder buildReminder(BorrowRecord record, String remindType, String result) {
        OverdueReminder reminder = new OverdueReminder();
        reminder.setBorrowRecordId(record.getId());
        reminder.setRemindType(remindType);
        if (REMIND_TYPE_RECALL.equals(remindType) || REMIND_TYPE_OVERDUE.equals(remindType)) {
            reminder.setRemindUserId(record.getUserId());
        } else {
            reminder.setRemindUserId(record.getUserId());
        }
        reminder.setResult(result);
        return reminder;
    }

    private Map<String, Object> toReminderItem(BorrowRecord record, int remindDays, LocalDateTime now) {
        LocalDate dueDate = record.getExpectReturnTime().toLocalDate();
        boolean overdue = Integer.valueOf(1).equals(record.getIsOverdue())
                || record.getExpectReturnTime().isBefore(now);
        if (!overdue && !dueDate.minusDays(remindDays).isBefore(now.toLocalDate())) {
            return null; // 未临期也未逾期
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("borrowRecordId", record.getId());
        item.put("equipmentName", equipmentName(record.getEquipmentId()));
        item.put("expectReturnTime", DateTimeUtil.format(record.getExpectReturnTime()));
        item.put("overdue", overdue);
        item.put("days", overdue
                ? overdueDays(record, now)
                : (int) Math.max(0, ChronoUnit.DAYS.between(now.toLocalDate(), dueDate)));
        return item;
    }

    private int overdueDays(BorrowRecord record, LocalDateTime now) {
        LocalDateTime end = record.getActualReturnTime() != null ? record.getActualReturnTime() : now;
        LocalDate start = record.getExpectReturnTime() != null
                ? record.getExpectReturnTime().toLocalDate() : now.toLocalDate();
        return (int) Math.max(0, ChronoUnit.DAYS.between(start, end.toLocalDate()));
    }

    private String equipmentName(Long equipmentId) {
        return equipmentRepository.findById(equipmentId).map(Equipment::getName).orElse(null);
    }

    private Map<String, Object> toMap(OverdueReminder reminder) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", reminder.getId());
        map.put("borrowRecordId", reminder.getBorrowRecordId());
        map.put("remindType", reminder.getRemindType());
        map.put("remindUserId", reminder.getRemindUserId());
        map.put("remindTime", DateTimeUtil.format(reminder.getRemindTime()));
        map.put("result", reminder.getResult());
        return map;
    }
}