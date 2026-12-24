package com.example.labequipmentborrowingsystem.system.service;

import com.example.labequipmentborrowingsystem.common.constant.OperationType;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.system.entity.OperationLog;
import com.example.labequipmentborrowingsystem.system.repository.OperationLogRepository;
import com.example.labequipmentborrowingsystem.user.entity.User;
import com.example.labequipmentborrowingsystem.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 操作日志服务（M10）。
 * 提供后台分页查询，以及供各业务服务调用的日志落库能力。
 * 定时任务等系统操作记录为内置 system 用户（id=999），见数据库设计文档。
 */
@Service
public class OperationLogService {

    public static final long SYSTEM_USER_ID = 999L;

    private final OperationLogRepository logRepository;
    private final UserRepository userRepository;

    public OperationLogService(OperationLogRepository logRepository, UserRepository userRepository) {
        this.logRepository = logRepository;
        this.userRepository = userRepository;
    }

    /** GET /api/admin/logs —— 操作日志分页 */
    public PageResult<Map<String, Object>> pageLogs(Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        Long operatorId = ValueUtils.longOf(query, "operatorId");
        String operationType = ValueUtils.str(query, "operationType");
        String targetType = ValueUtils.str(query, "targetType");
        Long targetId = ValueUtils.longOf(query, "targetId");
        String startTime = ValueUtils.str(query, "startTime");
        String endTime = ValueUtils.str(query, "endTime");

        Specification<OperationLog> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (operatorId != null) {
                predicates.add(cb.equal(root.get("operatorId"), operatorId));
            }
            if (operationType != null && !operationType.isBlank()) {
                predicates.add(cb.equal(root.get("operationType"), operationType));
            }
            if (targetType != null && !targetType.isBlank()) {
                predicates.add(cb.equal(root.get("targetType"), targetType));
            }
            if (targetId != null) {
                predicates.add(cb.equal(root.get("targetId"), targetId));
            }
            if (startTime != null && !startTime.isBlank()) {
                LocalDateTime start = DateTimeUtil.parseDateTime(startTime);
                if (start != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createTime"), start));
                }
            }
            if (endTime != null && !endTime.isBlank()) {
                LocalDateTime end = DateTimeUtil.parseDateTime(endTime);
                if (end != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createTime"), end));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(Math.max(0, page - 1), size, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<OperationLog> result = logRepository.findAll(spec, pageable);
        List<Map<String, Object>> list = result.getContent().stream().map(this::toMap).toList();
        return PageResult.of(list, result.getTotalElements(), page, size);
    }

    /** 业务操作日志落库公共方法 */
    @Transactional
    public void record(Long operatorId, String operationType, String targetType, Long targetId, String detail) {
        OperationLog log = new OperationLog();
        log.setOperatorId(operatorId == null ? SYSTEM_USER_ID : operatorId);
        log.setOperatorName(resolveOperatorName(log.getOperatorId()));
        log.setOperationType(operationType != null ? operationType : OperationType.LOGIN);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(detail);
        logRepository.save(log);
    }

    private String resolveOperatorName(Long operatorId) {
        return userRepository.findById(operatorId)
                .map(User::getRealName)
                .orElse(null);
    }

    private Map<String, Object> toMap(OperationLog log) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", log.getId());
        map.put("operatorId", log.getOperatorId());
        map.put("operatorName", log.getOperatorName());
        map.put("operationType", log.getOperationType());
        map.put("targetType", log.getTargetType());
        map.put("targetId", log.getTargetId());
        map.put("detail", log.getDetail());
        map.put("createTime", DateTimeUtil.format(log.getCreateTime()));
        return map;
    }
}