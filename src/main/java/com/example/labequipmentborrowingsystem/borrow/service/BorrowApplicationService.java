package com.example.labequipmentborrowingsystem.borrow.service;

import com.example.labequipmentborrowingsystem.ai.service.AiApprovalService;
import com.example.labequipmentborrowingsystem.borrow.constant.ApplicationStatus;
import com.example.labequipmentborrowingsystem.borrow.constant.RecordStatus;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowApplication;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowRecord;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowApplicationRepository;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowRecordRepository;
import com.example.labequipmentborrowingsystem.common.constant.ConfigKeys;
import com.example.labequipmentborrowingsystem.common.constant.MessageType;
import com.example.labequipmentborrowingsystem.common.constant.OperationType;
import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.IdempotencyGuard;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.credit.service.CreditService;
import com.example.labequipmentborrowingsystem.equipment.constant.EquipmentStatus;
import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import com.example.labequipmentborrowingsystem.equipment.service.EquipmentStateService;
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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 借用申请服务（M04/M05）。
 * 申请单状态机：DRAFT → PENDING → APPROVED / REJECTED / CANCELLED，全部由服务层触发事件流转。
 * 审批通过时事务内锁定设备行校验库存，自动生成借用记录并刷新设备状态（状态机驱动，杜绝手工改状态）。
 */
@Service
public class BorrowApplicationService {

    private static final int PARAM_ERROR_CODE = 4000;
    private static final int NOT_FOUND_CODE = 4040;
    private static final int ILLEGAL_OP_CODE = 4090;
    private static final int DEVICE_NOT_BORROWABLE = 4091;
    private static final int QUANTITY_EXCEED = 4092;
    private static final int DUPLICATE_SUBMIT = 4093;
    private static final int BORROW_LIMIT = 4094;
    private static final int URGENT_VERIFY_FAILED = 4095;
    private static final int APPLICATION_STATE_CONFLICT = 1202;
    private static final int REJECT_REMARK_REQUIRED = 1203;
    private static final DateTimeFormatter NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 审批来源：人工 / AI 智能审批 */
    private static final String APPROVE_SOURCE_MANUAL = "MANUAL";
    private static final String APPROVE_SOURCE_AI = "AI";

    private final BorrowApplicationRepository applicationRepository;
    private final BorrowRecordRepository recordRepository;
    private final EquipmentRepository equipmentRepository;
    private final EquipmentStateService stateService;
    private final SystemConfigService configService;
    private final MessageService messageService;
    private final OperationLogService logService;
    private final UserRepository userRepository;
    private final AiApprovalService aiApprovalService;
    private final CreditService creditService;
    private final BorrowReturnService returnService;

    public BorrowApplicationService(BorrowApplicationRepository applicationRepository,
                                    BorrowRecordRepository recordRepository,
                                    EquipmentRepository equipmentRepository,
                                    EquipmentStateService stateService,
                                    SystemConfigService configService,
                                    MessageService messageService,
                                    OperationLogService logService,
                                    UserRepository userRepository,
                                    AiApprovalService aiApprovalService,
                                    CreditService creditService,
                                    BorrowReturnService returnService) {
        this.applicationRepository = applicationRepository;
        this.recordRepository = recordRepository;
        this.equipmentRepository = equipmentRepository;
        this.stateService = stateService;
        this.configService = configService;
        this.messageService = messageService;
        this.logService = logService;
        this.userRepository = userRepository;
        this.aiApprovalService = aiApprovalService;
        this.creditService = creditService;
        this.returnService = returnService;
    }

    /** POST /api/portal/applications —— 创建申请（草稿） */
    @Transactional
    public Map<String, Object> createApplication(Long userId, Map<String, Object> body, String idempotencyKey) {
        String guardKey = idempotencyKey != null && !idempotencyKey.isBlank()
                ? "apply:" + idempotencyKey : "apply:" + userId + ":" + LocalDateTime.now().format(NO_FORMATTER);
        if (!IdempotencyGuard.tryAcquire(guardKey)) {
            throw new BizException(DUPLICATE_SUBMIT, "重复提交，请勿重复操作");
        }
        try {
            BorrowApplication application = buildApplication(userId, body);
            application = applicationRepository.save(application);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", application.getId());
            data.put("applicationNo", application.getApplicationNo());
            data.put("status", application.getStatus());
            return data;
        } finally {
            IdempotencyGuard.release(guardKey);
        }
    }

    /** PUT /api/portal/applications/{id} —— 编辑申请（仅 DRAFT / REJECTED 可编辑） */
    @Transactional
    public void editApplication(Long userId, Long id, Map<String, Object> body) {
        BorrowApplication application = findOwnedOrThrow(userId, id);
        if (!ApplicationStatus.DRAFT.equals(application.getStatus())
                && !ApplicationStatus.REJECTED.equals(application.getStatus())) {
            throw new BizException(ILLEGAL_OP_CODE, "仅草稿或已驳回状态可编辑");
        }
        applyBody(application, userId, body);
        applicationRepository.save(application);
    }

    /** POST /api/portal/applications/{id}/submit —— 提交申请（DRAFT/REJECTED → PENDING），急用申请即时触发 AI 自动审批 */
    @Transactional
    public Map<String, Object> submitApplication(Long userId, Long id) {
        BorrowApplication application = findOwnedOrThrow(userId, id);
        if (!ApplicationStatus.DRAFT.equals(application.getStatus())
                && !ApplicationStatus.REJECTED.equals(application.getStatus())) {
            throw new BizException(ILLEGAL_OP_CODE, "仅草稿或已驳回状态可提交");
        }
        application.setStatus(ApplicationStatus.PENDING);
        applicationRepository.save(application);
        logService.record(userId, OperationType.SUBMIT, "BORROW_APPLICATION", application.getId(),
                "提交申请：" + application.getApplicationNo());

        // 距预计开始时间已在自动审批窗口内的急用申请，提交后立即评估，无需等待定时任务
        if (shouldAutoApproveOnSubmit(application)) {
            try {
                autoApproveOne(application.getId());
            } catch (Exception e) {
                logService.record(OperationLogService.SYSTEM_USER_ID, OperationType.AI_APPROVE,
                        "BORROW_APPLICATION", application.getId(), "AI 自动审批失败：" + e.getMessage());
            }
        }
        // 未自动通过（非急用或评估未通过）时，再通知管理员人工审批
        if (ApplicationStatus.PENDING.equals(application.getStatus())) {
            notifyAdmins("新的借用申请待审批",
                    "用户提交了借用申请 " + application.getApplicationNo() + "，请及时审批。");
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", application.getId());
        data.put("status", application.getStatus());
        return data;
    }

    /** 提交时是否即时触发 AI 自动审批：开关开启 + AI 启用 + 距预计开始时间 ≤ N 分钟 */
    private boolean shouldAutoApproveOnSubmit(BorrowApplication application) {
        if (!configService.getBool(ConfigKeys.AI_AUTO_APPROVE_ENABLED, false)) {
            return false;
        }
        if (!aiApprovalService.isEnabled()) {
            return false;
        }
        int minutes = configService.getInt(ConfigKeys.AI_AUTO_APPROVE_MINUTES, 30);
        return !application.getExpectStartTime().isAfter(LocalDateTime.now().plusMinutes(minutes));
    }

    /** POST /api/portal/applications/{id}/cancel —— 取消申请（仅 DRAFT 或 PENDING） */
    @Transactional
    public void cancelApplication(Long userId, Long id) {
        BorrowApplication application = findOwnedOrThrow(userId, id);
        if (!ApplicationStatus.DRAFT.equals(application.getStatus())
                && !ApplicationStatus.PENDING.equals(application.getStatus())) {
            throw new BizException(ILLEGAL_OP_CODE, "仅草稿或待审批状态可取消");
        }
        application.setStatus(ApplicationStatus.CANCELLED);
        applicationRepository.save(application);
        logService.record(userId, OperationType.CANCEL, "BORROW_APPLICATION", application.getId(),
                "取消申请：" + application.getApplicationNo());
    }

    /**
     * POST /api/portal/applications/urgent —— 急用借用申请。
     * 触发条件：设备全部处于「归还待核验」、无在库可用库存。流程：
     * 锁定设备 → 收集归还待核验记录（含归还人背景） → AI 结合申请人信息与信用分、归还人信用与归还描述评定 →
     * 通过后创建并提交急用申请（标记 is_urgent=1，此时不释放库存） →
     * 若满足 AI 自动审批触发条件（预计开始时间 ≤ 当前时间 + N 分钟）则自动审批借出，
     * 否则仅提交申请等待人工审批或定时任务进入窗口后自动审批。
     * 归还待核验库存的释放统一延迟到审批通过时执行，保证「可借依旧为 0、归还待核验 -1」，避免可借 +1 错账。
     */
    @Transactional
    public Map<String, Object> urgentApply(Long userId, Map<String, Object> body, String idempotencyKey) {
        String guardKey = idempotencyKey != null && !idempotencyKey.isBlank()
                ? "urgent:" + idempotencyKey : "urgent:" + userId + ":" + LocalDateTime.now().format(NO_FORMATTER);
        if (!IdempotencyGuard.tryAcquire(guardKey)) {
            throw new BizException(DUPLICATE_SUBMIT, "重复提交，请勿重复操作");
        }
        try {
            Long equipmentId = ValueUtils.longOf(body, "equipmentId");
            if (equipmentId == null) {
                throw new BizException(PARAM_ERROR_CODE, "缺少设备");
            }
            // 悲观锁锁定设备行，防并发超卖/重复释放
            Equipment equipment = equipmentRepository.findWithLockById(equipmentId)
                    .filter(e -> e.getDeleted() == null || e.getDeleted() == 0)
                    .orElseThrow(() -> new BizException(DEVICE_NOT_BORROWABLE, "设备当前不可借"));
            String stored = equipment.getStatus();
            if (EquipmentStatus.REPAIRING.equals(stored)
                    || EquipmentStatus.MAINTENANCE.equals(stored)
                    || EquipmentStatus.SCRAPPED.equals(stored)) {
                throw new BizException(DEVICE_NOT_BORROWABLE, "设备当前不可借");
            }
            if (stateService.availableQuantity(equipment) > 0) {
                throw new BizException(ILLEGAL_OP_CODE, "设备仍有可用库存，请直接提交借用申请");
            }
            if (!recordRepository.findByEquipmentIdAndStatus(equipmentId, RecordStatus.BORROWING).isEmpty()) {
                throw new BizException(ILLEGAL_OP_CODE, "设备仍存在借用中记录，不满足全部归还待核验条件");
            }
            List<Map<String, Object>> declarations = returnService.pendingReturnDeclarations(equipmentId);
            if (declarations.isEmpty()) {
                throw new BizException(ILLEGAL_OP_CODE, "当前无归还待核验记录，无法发起急用");
            }

            // 组装 AI 急用归还核验上下文：申请人个人信息与信用分 + 归还待核验记录（含归还人背景）
            int returnerMinCredit = configService.getInt(ConfigKeys.URGENT_VERIFY_RETURNER_MIN_CREDIT, 80);
            Map<String, Object> ctx = new LinkedHashMap<>();
            ctx.put("applicantName", userRepository.findById(userId).map(User::getRealName).orElse(""));
            ctx.put("creditScore", creditService.getCreditScore(userId));
            ctx.put("minCredit", configService.getInt(ConfigKeys.URGENT_VERIFY_MIN_CREDIT, 80));
            ctx.put("returnerMinCredit", returnerMinCredit);
            ctx.put("returnDeclarations", declarations);
            Map<String, Object> evaluation = aiApprovalService.verifyReturnUrgent(ctx);
            if (!Boolean.TRUE.equals(evaluation.get("pass"))) {
                throw new BizException(URGENT_VERIFY_FAILED, "急用归还核验未通过：" + evaluation.get("reason"));
            }

            // 急用申请：AI 归还核验通过，先创建待审批申请（此处不释放归还待核验库存）。
            // 库存释放延迟到审批通过时执行，避免「仅提交申请」阶段归还待核验库存被释放后
            // 以「可借 +1」状态暴露，导致可借数量错账。
            BorrowApplication application = buildApplication(userId, body, true);
            application.setIsUrgent(1);
            application = applicationRepository.save(application);
            application.setStatus(ApplicationStatus.PENDING);
            applicationRepository.save(application);
            logService.record(userId, OperationType.SUBMIT, "BORROW_APPLICATION", application.getId(),
                    "提交急用申请：" + application.getApplicationNo());

            // 符合 AI 自动审批触发条件（距预计开始时间 ≤ N 分钟）时立即自动审批借出；
            // 否则仅提交申请，等待管理员人工审批或定时任务在进入窗口后自动审批。
            BorrowRecord record = null;
            if (shouldAutoApproveOnSubmit(application)) {
                record = approveCore(application, OperationLogService.SYSTEM_USER_ID,
                        "AI 急用归还核验通过，自动借出：" + evaluation.get("reason"),
                        APPROVE_SOURCE_AI, OperationType.AI_APPROVE,
                        "AI 急用归还核验通过，自动借出：" + application.getApplicationNo());
            } else {
                notifyAdmins("新的急用借用申请待审批",
                        "用户提交了急用借用申请 " + application.getApplicationNo() + "，请及时审批。");
            }

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("urgent", true);
            data.put("applicationId", application.getId());
            data.put("applicationNo", application.getApplicationNo());
            data.put("status", application.getStatus());
            data.put("borrowRecordId", record != null ? record.getId() : null);
            data.put("verifySuggestion", evaluation.get("suggestion"));
            return data;
        } finally {
            IdempotencyGuard.release(guardKey);
        }
    }

    /** GET /api/portal/applications —— 我的申请列表 */
    public PageResult<Map<String, Object>> pageMyApplications(Long userId, Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        String status = ValueUtils.str(query, "status");

        Specification<BorrowApplication> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("userId"), userId));
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return doPage(spec, page, size, "manage").toPageResult();
    }

    /** GET /api/admin/applications —— 审批列表（默认 pending） */
    public PageResult<Map<String, Object>> pageApplications(Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        String status = ValueUtils.str(query, "status", "pending");
        String keyword = ValueUtils.str(query, "keyword");

        String normalized = normalizeStatus(status);
        Specification<BorrowApplication> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (normalized != null) {
                predicates.add(cb.equal(root.get("status"), normalized));
            }
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword + "%";
                predicates.add(cb.or(
                        cb.like(root.get("applicationNo"), like),
                        cb.like(root.get("purpose"), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return doPage(spec, page, size, "admin").toPageResult();
    }

    /** GET /api/portal/applications/{id} —— 申请详情 */
    public Map<String, Object> applicationDetail(Long userId, Long id) {
        BorrowApplication application = findOwnedOrThrow(userId, id);
        Map<String, Object> map = toDetailMap(application);
        // 已通过时返回关联借用记录 ID
        if (ApplicationStatus.APPROVED.equals(application.getStatus())) {
            recordRepository.findByApplicationId(application.getId())
                    .ifPresent(record -> map.put("borrowRecordId", record.getId()));
        }
        return map;
    }

    /** POST /api/admin/applications/{id}/approve —— 审批通过（事务内锁设备行校验库存） */
    @Transactional
    public Map<String, Object> approveApplication(Long approverId, Long id, Map<String, Object> body) {
        BorrowApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "申请不存在或已处理"));
        if (!ApplicationStatus.PENDING.equals(application.getStatus())) {
            throw new BizException(APPLICATION_STATE_CONFLICT, "仅待审批状态可审批");
        }

        BorrowRecord record = approveCore(application, approverId, ValueUtils.str(body, "approveRemark"),
                APPROVE_SOURCE_MANUAL, OperationType.APPROVE, "审批通过：" + application.getApplicationNo());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("borrowRecordId", record.getId());
        return data;
    }

    /** 单笔 AI 自动审批（独立事务，由 AiAutoApprovalScheduler 定时调用）。评估正常则自动通过，否则仅留痕转人工。 */
    @Transactional
    public void autoApproveOne(Long id) {
        BorrowApplication application = applicationRepository.findById(id).orElse(null);
        if (application == null || !ApplicationStatus.PENDING.equals(application.getStatus())) {
            return;
        }
        // 急用申请已通过 AI 归还核验，进入自动审批窗口后直接释放归还待核验库存并借出；
        // 不走标准审批评估（此时库存尚未释放，标准评估会因可用库存不足而误判）。
        if (isUrgentApplication(application)) {
            approveCore(application, OperationLogService.SYSTEM_USER_ID,
                    "AI 急用归还核验通过，自动借出",
                    APPROVE_SOURCE_AI, OperationType.AI_APPROVE,
                    "AI 急用自动审批通过：" + application.getApplicationNo());
            return;
        }
        Map<String, Object> evaluation = aiApprovalService.autoEvaluate(buildAiContext(application));
        boolean normal = Boolean.TRUE.equals(evaluation.get("normal"));
        application.setSummary((String) evaluation.get("suggestion"));
        application.setAutoEvaluateTime(LocalDateTime.now());
        application = applicationRepository.save(application);

        if (!normal) {
            logService.record(OperationLogService.SYSTEM_USER_ID, OperationType.AI_APPROVE,
                    "BORROW_APPLICATION", application.getId(),
                    "AI 自动审批评估未通过，转人工审批：" + evaluation.get("reason"));
            return;
        }

        approveCore(application, OperationLogService.SYSTEM_USER_ID,
                "AI 自动审批通过：" + evaluation.get("reason"),
                APPROVE_SOURCE_AI, OperationType.AI_APPROVE,
                "AI 自动审批通过：" + application.getApplicationNo() + "（" + evaluation.get("reason") + "）");
    }

    /** POST /api/admin/applications/{id}/certify —— 管理员认定 AI 自动审批结果（留痕） */
    @Transactional
    public void certifyAiApproval(Long approverId, Long id, Map<String, Object> body) {
        BorrowApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "申请不存在或已处理"));
        if (!ApplicationStatus.APPROVED.equals(application.getStatus())
                || !APPROVE_SOURCE_AI.equals(application.getApproveSource())) {
            throw new BizException(ILLEGAL_OP_CODE, "仅 AI 自动审批通过的申请可认定");
        }
        if (application.getCertifyTime() != null) {
            throw new BizException(APPLICATION_STATE_CONFLICT, "该申请已认定，请勿重复操作");
        }
        application.setCertifyTime(LocalDateTime.now());
        application.setCertifyRemark(ValueUtils.str(body, "certifyRemark"));
        applicationRepository.save(application);
        logService.record(approverId, OperationType.AI_APPROVE_CERTIFY, "BORROW_APPLICATION", application.getId(),
                "管理员认定 AI 审批结果：" + application.getApplicationNo());
    }

    /** 审批通过核心流程（人工与 AI 自动审批共用）：锁设备行校验库存、生成借用记录并刷新设备状态 */
    private BorrowRecord approveCore(BorrowApplication application, Long approverId, String remark,
                                     String approveSource, String operationType, String logDetail) {
        // 悲观锁锁定设备行，防并发超卖
        Equipment equipment = equipmentRepository.findWithLockById(application.getEquipmentId())
                .orElseThrow(() -> new BizException(DEVICE_NOT_BORROWABLE, "设备当前不可借"));
        // 急用申请：审批通过时先释放归还待核验库存，使释放的库存落到急用申请人名下，
        // 保证「可借依旧为 0、归还待核验 -1」，避免出现可借 +1 的错账。
        if (isUrgentApplication(application)) {
            releaseUrgentPendingStock(equipment, application.getBorrowQuantity(), approverId);
        }
        checkBorrowable(equipment);
        if (application.getBorrowQuantity() > stateService.availableQuantity(equipment)) {
            throw new BizException(QUANTITY_EXCEED, "借用数量超过库存");
        }

        application.setStatus(ApplicationStatus.APPROVED);
        application.setApproverId(approverId);
        application.setApproveTime(LocalDateTime.now());
        application.setApproveRemark(remark);
        application.setApproveSource(approveSource);
        applicationRepository.save(application);

        // 生成借用记录（借用中）
        BorrowRecord record = new BorrowRecord();
        record.setApplicationId(application.getId());
        record.setUserId(application.getUserId());
        record.setEquipmentId(application.getEquipmentId());
        record.setBorrowQuantity(application.getBorrowQuantity());
        record.setBorrowedTime(LocalDateTime.now());
        record.setExpectReturnTime(application.getExpectEndTime());
        record.setStatus(RecordStatus.BORROWING);
        record.setIsOverdue(0);
        record = recordRepository.save(record);

        // 设备状态自动流转（在库 → 借出）
        stateService.refreshStatus(equipment);

        messageService.send(application.getUserId(), "审批结果通知",
                "您的借用申请 " + application.getApplicationNo() + " 已审批通过，请注意按时归还。",
                MessageType.APPROVE_RESULT);
        logService.record(approverId, operationType, "BORROW_APPLICATION", application.getId(), logDetail);
        return record;
    }

    /** POST /api/admin/applications/{id}/reject —— 审批驳回（approveRemark 必填） */
    @Transactional
    public void rejectApplication(Long approverId, Long id, Map<String, Object> body) {
        BorrowApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new BizException(APPLICATION_STATE_CONFLICT, "申请不存在或已处理"));
        if (!ApplicationStatus.PENDING.equals(application.getStatus())) {
            throw new BizException(APPLICATION_STATE_CONFLICT, "仅待审批状态可审批");
        }
        String remark = ValueUtils.str(body, "approveRemark");
        if (remark == null || remark.isBlank()) {
            throw new BizException(REJECT_REMARK_REQUIRED, "驳回必须填写原因");
        }
        application.setStatus(ApplicationStatus.REJECTED);
        application.setApproverId(approverId);
        application.setApproveTime(LocalDateTime.now());
        application.setApproveRemark(remark);
        applicationRepository.save(application);

        messageService.send(application.getUserId(), "审批结果通知",
                "您的借用申请 " + application.getApplicationNo() + " 已被驳回：" + remark,
                MessageType.APPROVE_RESULT);
        logService.record(approverId, OperationType.REJECT, "BORROW_APPLICATION", application.getId(),
                "审批驳回：" + application.getApplicationNo());
    }

    /** POST /api/admin/applications/{id}/ai-suggestion —— 生成 AI 智能审批建议（并持久化到 summary） */
    public Map<String, Object> generateApprovalSuggestion(Long id) {
        if (!aiApprovalService.isEnabled()) {
            throw new BizException(ILLEGAL_OP_CODE, "AI 智能审批建议未启用，请先在系统配置中开启");
        }
        BorrowApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "申请不存在或已处理"));
        if (!ApplicationStatus.PENDING.equals(application.getStatus())) {
            throw new BizException(APPLICATION_STATE_CONFLICT, "仅待审批状态可生成建议");
        }
        String suggestion = aiApprovalService.generateSuggestion(buildAiContext(application));
        application.setSummary(suggestion);
        applicationRepository.save(application);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("suggestion", suggestion);
        return data;
    }

    /** POST /api/admin/applications/{id}/ai-opinion —— 基于已生成的 AI 审批建议生成可直接填写的审批意见 */
    public Map<String, Object> generateApprovalOpinion(Long id) {
        if (!aiApprovalService.isEnabled()) {
            throw new BizException(ILLEGAL_OP_CODE, "AI 智能审批建议未启用，请先在系统配置中开启");
        }
        BorrowApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "申请不存在或已处理"));
        if (!ApplicationStatus.PENDING.equals(application.getStatus())) {
            throw new BizException(APPLICATION_STATE_CONFLICT, "仅待审批状态可生成意见");
        }
        String suggestion = application.getSummary();
        if (suggestion == null || suggestion.isBlank()) {
            throw new BizException(PARAM_ERROR_CODE, "请先生成 AI 审批建议");
        }
        String opinion = aiApprovalService.generateOpinion(suggestion);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("opinion", opinion);
        return data;
    }

    /** 组装 AI 建议上下文：申请人信用/逾期、设备占用、申请内容 */
    private Map<String, Object> buildAiContext(BorrowApplication application) {
        User user = userRepository.findById(application.getUserId()).orElse(null);
        Equipment equipment = equipmentRepository.findById(application.getEquipmentId()).orElse(null);

        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("applicationNo", application.getApplicationNo());
        ctx.put("userName", user != null ? user.getRealName() : null);
        ctx.put("creditScore", creditService.getCreditScore(application.getUserId()));
        ctx.put("overdueCount", creditService.overdueCount(application.getUserId()));
        ctx.put("borrowCount", recordRepository.countByUserId(application.getUserId()));
        ctx.put("equipmentName", equipment != null ? equipment.getName() : null);
        ctx.put("equipmentStatus", equipment != null ? equipment.getStatus() : null);
        ctx.put("availableQuantity", equipment != null ? stateService.availableQuantity(equipment) : 0);
        ctx.put("borrowQuantity", application.getBorrowQuantity());
        ctx.put("purpose", application.getPurpose());
        ctx.put("expectStartTime", DateTimeUtil.format(application.getExpectStartTime()));
        ctx.put("expectEndTime", DateTimeUtil.format(application.getExpectEndTime()));
        return ctx;
    }

    /** 是否为急用申请（审批通过时需先释放归还待核验库存） */
    private boolean isUrgentApplication(BorrowApplication application) {
        return application.getIsUrgent() != null && application.getIsUrgent() == 1;
    }

    /** 急用申请审批通过时，释放「借用数量」对应的归还待核验库存 */
    private void releaseUrgentPendingStock(Equipment equipment, int borrowQuantity, Long operatorId) {
        int returnerMinCredit = configService.getInt(ConfigKeys.URGENT_VERIFY_RETURNER_MIN_CREDIT, 80);
        int released = 0;
        while (released < borrowQuantity) {
            BorrowRecord picked = returnService.pickBestPendingReturn(equipment.getId(), returnerMinCredit);
            if (picked == null) {
                throw new BizException(URGENT_VERIFY_FAILED, "可释放的归还待核验库存不足，无法完成急用借出");
            }
            int need = borrowQuantity - released;
            int pickedQuantity = picked.getBorrowQuantity() == null ? 0 : picked.getBorrowQuantity();
            returnService.autoVerifySinglePendingReturn(picked.getId(), operatorId, need);
            released += Math.min(need, pickedQuantity);
        }
    }

    // ==================== 内部方法 ====================

    private BorrowApplication buildApplication(Long userId, Map<String, Object> body) {
        return buildApplication(userId, body, false);
    }

    private BorrowApplication buildApplication(Long userId, Map<String, Object> body, boolean skipStockCheck) {
        BorrowApplication application = new BorrowApplication();
        application.setUserId(userId);
        application.setPurpose("");
        // 先构造再填充，校验通过后生成申请单号
        applyBody(application, userId, body, skipStockCheck);
        application.setApplicationNo(generateApplicationNo());
        application.setStatus(ApplicationStatus.DRAFT);
        return application;
    }

    private void applyBody(BorrowApplication application, Long userId, Map<String, Object> body) {
        applyBody(application, userId, body, false);
    }

    private void applyBody(BorrowApplication application, Long userId, Map<String, Object> body, boolean skipStockCheck) {
        Long equipmentId = ValueUtils.longOf(body, "equipmentId");
        Integer borrowQuantity = ValueUtils.intOf(body, "borrowQuantity", null);
        String start = ValueUtils.str(body, "expectStartTime");
        String end = ValueUtils.str(body, "expectEndTime");
        String purpose = ValueUtils.str(body, "purpose");
        if (equipmentId == null || borrowQuantity == null
                || start == null || end == null || purpose == null || purpose.isBlank()) {
            throw new BizException(PARAM_ERROR_CODE, "设备、数量、时间、用途不能为空");
        }
        LocalDateTime startTime = DateTimeUtil.parseDateTime(start);
        LocalDateTime endTime = DateTimeUtil.parseDateTime(end);
        if (startTime == null || endTime == null) {
            throw new BizException(PARAM_ERROR_CODE, "时间格式错误，应为 yyyy-MM-dd HH:mm:ss");
        }
        if (endTime.isBefore(startTime) || endTime.isEqual(startTime)) {
            throw new BizException(4005, "结束时间必须晚于开始时间");
        }
        if (borrowQuantity <= 0) {
            throw new BizException(PARAM_ERROR_CODE, "借用数量必须大于 0");
        }

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .filter(e -> e.getDeleted() == null || e.getDeleted() == 0)
                .orElseThrow(() -> new BizException(DEVICE_NOT_BORROWABLE, "设备当前不可借"));
        // 急用申请跳过可用库存校验：归还待核验库存尚未释放，可用库存为 0，
        // 库存校验延迟到审批通过（释放归还待核验库存）后执行。
        if (!skipStockCheck) {
            checkBorrowable(equipment);
            if (borrowQuantity > stateService.availableQuantity(equipment)) {
                throw new BizException(QUANTITY_EXCEED, "借用数量超过库存");
            }
        }
        checkBorrowLimit(userId, endTime, startTime);

        application.setEquipmentId(equipmentId);
        application.setBorrowQuantity(borrowQuantity);
        application.setExpectStartTime(startTime);
        application.setExpectEndTime(endTime);
        application.setPurpose(purpose);
    }

    /** 设备可借校验：非维修/维护/报废，且可借数量 > 0（借出/归还待验核状态下有余量也可借） */
    private void checkBorrowable(Equipment equipment) {
        String stored = equipment.getStatus();
        if (EquipmentStatus.REPAIRING.equals(stored)
                || EquipmentStatus.MAINTENANCE.equals(stored)
                || EquipmentStatus.SCRAPPED.equals(stored)) {
            throw new BizException(DEVICE_NOT_BORROWABLE, "设备当前不可借");
        }
        if (stateService.availableQuantity(equipment) <= 0) {
            throw new BizException(DEVICE_NOT_BORROWABLE, "设备当前不可借");
        }
    }

    /** 借用限制：同时借用数量上限（max_borrow_count）与单次时限（max_borrow_days） */
    private void checkBorrowLimit(Long userId, LocalDateTime endTime, LocalDateTime startTime) {
        int maxCount = configService.getInt(ConfigKeys.MAX_BORROW_COUNT, 5);
        // 同时借用数量 = 借用中记录 + 待审批申请。归还待核验表示用户已归还（等待管理员验核），
        // 不再占用「同时借用」额度，避免急用场景下已归还设备仍占用额度导致误判超上限。
        long activeBorrowing = recordRepository.findByUserIdAndStatusIn(
                        userId, List.of(RecordStatus.BORROWING))
                .stream().filter(r -> r.getBorrowQuantity() != null).count();
        long pendingCount = applicationRepository.findAll(
                        (Specification<BorrowApplication>) (root, criteria, cb) -> cb.and(
                                cb.equal(root.get("userId"), userId),
                                cb.equal(root.get("status"), ApplicationStatus.PENDING)))
                .size();
        if (activeBorrowing + pendingCount >= maxCount) {
            throw new BizException(BORROW_LIMIT, "超出同时借用数量上限");
        }
        int maxDays = configService.getInt(ConfigKeys.MAX_BORROW_DAYS, 14);
        // 精确到时分秒：结束时间不得晚于「开始时间 + 最长借用天数」
        if (endTime.isAfter(startTime.plusDays(maxDays))) {
            throw new BizException(BORROW_LIMIT, "单次借用时长超出上限（最长 " + maxDays + " 天）");
        }
    }

    /** 借用规则：返回用户端可借时长/数量上限，供前端做日期高亮与超时提示 */
    public Map<String, Object> borrowRule() {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("maxBorrowDays", configService.getInt(ConfigKeys.MAX_BORROW_DAYS, 14));
        rule.put("maxBorrowCount", configService.getInt(ConfigKeys.MAX_BORROW_COUNT, 5));
        return rule;
    }

    private String generateApplicationNo() {
        LocalDate today = LocalDate.now();
        String prefix = "AP" + today.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long count = applicationRepository.countByApplicationNoStartingWith(prefix);
        return prefix + String.format("%03d", count + 1);
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank() || "pending".equalsIgnoreCase(status)) {
            return ApplicationStatus.PENDING;
        }
        if ("approved".equalsIgnoreCase(status)) {
            return ApplicationStatus.APPROVED;
        }
        if ("rejected".equalsIgnoreCase(status)) {
            return ApplicationStatus.REJECTED;
        }
        if ("cancelled".equalsIgnoreCase(status) || "canceled".equalsIgnoreCase(status)) {
            return ApplicationStatus.CANCELLED;
        }
        if ("draft".equalsIgnoreCase(status)) {
            return ApplicationStatus.DRAFT;
        }
        return null;
    }

    private PaginationResult doPage(Specification<BorrowApplication> spec, int page, int size, String view) {
        PageRequest pageable = PageRequest.of(Math.max(0, page - 1), size, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<BorrowApplication> result = applicationRepository.findAll(spec, pageable);
        List<Map<String, Object>> list = result.getContent().stream()
                .map(app -> "admin".equals(view) ? toAdminMap(app) : toListMap(app))
                .toList();
        return new PaginationResult(list, result.getTotalElements(), page, size);
    }

    private BorrowApplication findOwnedOrThrow(Long userId, Long id) {
        BorrowApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "申请不存在或已处理"));
        if (!application.getUserId().equals(userId)) {
            throw new BizException(NOT_FOUND_CODE, "申请不存在或已处理");
        }
        return application;
    }

    private void notifyAdmins(String title, String content) {
        userRepository.findByDeletedAndRoles_RoleCode(0, "ADMIN")
                .forEach(admin -> messageService.send(admin.getId(), title, content, MessageType.REMIND));
    }

    private Map<String, Object> toListMap(BorrowApplication application) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", application.getId());
        map.put("applicationNo", application.getApplicationNo());
        map.put("equipmentId", application.getEquipmentId());
        map.put("equipmentName", equipmentRepository.findById(application.getEquipmentId())
                .map(Equipment::getName).orElse(null));
        map.put("borrowQuantity", application.getBorrowQuantity());
        map.put("expectStartTime", DateTimeUtil.format(application.getExpectStartTime()));
        map.put("expectEndTime", DateTimeUtil.format(application.getExpectEndTime()));
        map.put("status", application.getStatus());
        map.put("createTime", DateTimeUtil.format(application.getCreateTime()));
        return map;
    }

    private Map<String, Object> toAdminMap(BorrowApplication application) {
        Map<String, Object> map = toListMap(application);
        map.put("userId", application.getUserId());
        map.put("userName", userRepository.findById(application.getUserId())
                .map(User::getRealName).orElse(null));
        map.put("purpose", application.getPurpose());
        map.put("approverId", application.getApproverId());
        map.put("approveTime", DateTimeUtil.format(application.getApproveTime()));
        map.put("approveRemark", application.getApproveRemark());
        map.put("approveSource", application.getApproveSource());
        map.put("certifyTime", DateTimeUtil.format(application.getCertifyTime()));
        map.put("certifyRemark", application.getCertifyRemark());
        map.put("summary", application.getSummary());
        return map;
    }

    private Map<String, Object> toDetailMap(BorrowApplication application) {
        return toAdminMap(application);
    }

    /** 分页结果内部载体（避免直接依赖 PageResult 泛型推导歧义） */
    public static class PaginationResult {
        private final List<Map<String, Object>> list;
        private final long total;
        private final int page;
        private final int size;

        PaginationResult(List<Map<String, Object>> list, long total, int page, int size) {
            this.list = list;
            this.total = total;
            this.page = page;
            this.size = size;
        }

        public List<Map<String, Object>> getList() {
            return list;
        }

        public long getTotal() {
            return total;
        }

        public int getPage() {
            return page;
        }

        public int getSize() {
            return size;
        }

        public PageResult<Map<String, Object>> toPageResult() {
            return PageResult.of(list, total, page, size);
        }
    }
}