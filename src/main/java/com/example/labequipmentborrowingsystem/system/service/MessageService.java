package com.example.labequipmentborrowingsystem.system.service;

import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.system.entity.Message;
import com.example.labequipmentborrowingsystem.system.repository.MessageRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 站内消息服务（M09）。
 * 面向普通用户的查询使用当前登录用户（receiverId），发送为内部辅助方法供审批/归还/逾期等流程调用。
 */
@Service
public class MessageService {

    private static final int NOT_FOUND_CODE = 4040;

    private final MessageRepository messageRepository;

    public MessageService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    /** GET /api/portal/messages —— 我的消息列表 */
    public PageResult<Map<String, Object>> pageMyMessages(Long receiverId, Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        String msgType = ValueUtils.str(query, "msgType");
        Integer isRead = ValueUtils.intOf(query, "isRead", null);

        Specification<Message> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("receiverId"), receiverId));
            predicates.add(cb.equal(root.get("deleted"), 0));
            if (msgType != null && !msgType.isBlank()) {
                predicates.add(cb.equal(root.get("msgType"), msgType));
            }
            if (isRead != null) {
                predicates.add(cb.equal(root.get("isRead"), isRead));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(Math.max(0, page - 1), size, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<Message> result = messageRepository.findAll(spec, pageable);
        List<Map<String, Object>> list = result.getContent().stream().map(this::toMap).toList();
        return PageResult.of(list, result.getTotalElements(), page, size);
    }

    /** GET /api/portal/messages/unread-count —— 未读数 */
    public long unreadCount(Long receiverId) {
        return messageRepository.countByReceiverIdAndIsRead(receiverId, 0);
    }

    /** PUT /api/portal/messages/{id}/read —— 标记已读 */
    @Transactional
    public void markRead(Long receiverId, Long id) {
        Message message = messageRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "消息不存在或已删除"));
        if (!message.getReceiverId().equals(receiverId)) {
            throw new BizException(NOT_FOUND_CODE, "消息不存在或已删除");
        }
        message.setIsRead(1);
        messageRepository.save(message);
    }

    /** PUT /api/portal/messages/read-all —— 全部已读 */
    @Transactional
    public void markAllRead(Long receiverId) {
        List<Message> unread = messageRepository
                .findByReceiverIdAndIsReadAndDeleted(receiverId, 0, 0);
        unread.forEach(message -> message.setIsRead(1));
        messageRepository.saveAll(unread);
    }

    /** 内部发送消息（供审批结果、归还通知、逾期提醒等流程调用） */
    @Transactional
    public Message send(Long receiverId, String title, String content, String msgType) {
        Message message = new Message();
        message.setReceiverId(receiverId);
        message.setTitle(title);
        message.setContent(content);
        message.setMsgType(msgType);
        message.setIsRead(0);
        message.setDeleted(0);
        return messageRepository.save(message);
    }

    private Map<String, Object> toMap(Message message) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", message.getId());
        map.put("title", message.getTitle());
        map.put("content", message.getContent());
        map.put("msgType", message.getMsgType());
        map.put("isRead", message.getIsRead());
        map.put("createTime", DateTimeUtil.format(message.getCreateTime()));
        return map;
    }
}