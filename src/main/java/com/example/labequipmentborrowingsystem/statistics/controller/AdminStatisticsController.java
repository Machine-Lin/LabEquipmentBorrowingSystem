package com.example.labequipmentborrowingsystem.statistics.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.statistics.service.StatisticsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/statistics")
public class AdminStatisticsController {

    private final StatisticsService statisticsService;

    public AdminStatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('statistics:view')")
    public R<Map<String, Object>> summary() {
        return R.ok(statisticsService.summary());
    }

    @GetMapping("/usage")
    @PreAuthorize("hasAuthority('statistics:view')")
    public R<List<Map<String, Object>>> usage(@RequestParam Map<String, Object> query) {
        return R.ok(statisticsService.usage(
                ValueUtils.longOf(query, "categoryId"),
                ValueUtils.longOf(query, "equipmentId"),
                parseDate(query.get("startDate")),
                parseDate(query.get("endDate"))));
    }

    @GetMapping("/borrow-frequency")
    @PreAuthorize("hasAuthority('statistics:view')")
    public R<List<Map<String, Object>>> borrowFrequency(@RequestParam Map<String, Object> query) {
        return R.ok(statisticsService.borrowFrequency(
                ValueUtils.longOf(query, "categoryId"),
                ValueUtils.longOf(query, "equipmentId"),
                parseDate(query.get("startDate")),
                parseDate(query.get("endDate"))));
    }

    @GetMapping("/overdue")
    @PreAuthorize("hasAuthority('statistics:view')")
    public R<Map<String, Object>> overdue(@RequestParam Map<String, Object> query) {
        return R.ok(statisticsService.overdue(
                parseDate(query.get("startDate")),
                parseDate(query.get("endDate"))));
    }

    @GetMapping("/equipment-status")
    @PreAuthorize("hasAuthority('statistics:view')")
    public R<Map<String, Object>> equipmentStatus() {
        return R.ok(statisticsService.equipmentStatus());
    }

    @GetMapping("/export")
    @PreAuthorize("hasAuthority('statistics:view')")
    public void export(@RequestParam Map<String, Object> query, HttpServletResponse response) throws IOException {
        String type = ValueUtils.str(query, "type", "usage");
        String csv = statisticsService.export(type,
                ValueUtils.longOf(query, "categoryId"),
                ValueUtils.longOf(query, "equipmentId"),
                parseDate(query.get("startDate")),
                parseDate(query.get("endDate")));
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition",
                "attachment; filename=statistics_" + type + ".csv");
        response.getOutputStream().write(("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8));
        response.getOutputStream().flush();
    }

    private LocalDate parseDate(Object value) {
        if (value == null) {
            return null;
        }
        return DateTimeUtil.parseDate(String.valueOf(value));
    }
}