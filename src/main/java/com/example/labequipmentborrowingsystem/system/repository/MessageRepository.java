package com.example.labequipmentborrowingsystem.system.repository;

import com.example.labequipmentborrowingsystem.system.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long>, JpaSpecificationExecutor<Message> {

    long countByReceiverIdAndIsRead(Long receiverId, Integer isRead);

    List<Message> findByReceiverIdAndIsReadAndDeleted(Long receiverId, Integer isRead, Integer deleted);

    long countByReceiverIdAndMsgTypeAndCreateTimeGreaterThanEqual(Long receiverId, String msgType,
                                                                   LocalDateTime createTime);
}