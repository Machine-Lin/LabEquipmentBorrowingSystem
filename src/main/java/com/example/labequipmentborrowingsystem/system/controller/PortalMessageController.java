package com.example.labequipmentborrowingsystem.system.controller;

import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.system.service.MessageService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/portal/messages")
public class PortalMessageController {

    private final MessageService messageService;

    public PortalMessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('message:view')")
    public R<PageResult<Map<String, Object>>> pageMyMessages(@RequestParam Map<String, Object> query) {
        Long receiverId = SecurityUtils.requireCurrentUserId();
        return R.ok(messageService.pageMyMessages(receiverId, query));
    }

    @GetMapping("/unread-count")
    @PreAuthorize("hasAuthority('message:view')")
    public R<Long> unreadCount() {
        Long receiverId = SecurityUtils.requireCurrentUserId();
        return R.ok(messageService.unreadCount(receiverId));
    }

    @PutMapping("/{id}/read")
    @PreAuthorize("hasAuthority('message:view')")
    public R<Void> markRead(@PathVariable Long id) {
        Long receiverId = SecurityUtils.requireCurrentUserId();
        messageService.markRead(receiverId, id);
        return R.ok();
    }

    @PutMapping("/read-all")
    @PreAuthorize("hasAuthority('message:view')")
    public R<Void> markAllRead() {
        Long receiverId = SecurityUtils.requireCurrentUserId();
        messageService.markAllRead(receiverId);
        return R.ok();
    }
}