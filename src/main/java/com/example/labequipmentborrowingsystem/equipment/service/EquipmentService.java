package com.example.labequipmentborrowingsystem.equipment.service;

import com.example.labequipmentborrowingsystem.borrow.constant.RecordStatus;
import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.equipment.constant.EquipmentStatus;
import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import com.example.labequipmentborrowingsystem.equipment.entity.EquipmentCategory;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentCategoryRepository;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import com.example.labequipmentborrowingsystem.equipment.repository.RepairRecordRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * 设备台账服务（M02/M03）。
 * 列表/详情/看板对外状态与可用库存按系统设计文档 3.4 聚合规则计算（复用 EquipmentStateService）。
 */
@Service
public class EquipmentService {

    private static final int PARAM_ERROR_CODE = 4000;
    private static final int NOT_FOUND_CODE = 4040;
    private static final int NO_EXISTS_CODE = 1101;

    private final EquipmentRepository equipmentRepository;
    private final EquipmentCategoryRepository categoryRepository;
    private final RepairRecordRepository repairRecordRepository;
    private final EquipmentStateService stateService;

    public EquipmentService(EquipmentRepository equipmentRepository,
                            EquipmentCategoryRepository categoryRepository,
                            RepairRecordRepository repairRecordRepository,
                            EquipmentStateService stateService) {
        this.equipmentRepository = equipmentRepository;
        this.categoryRepository = categoryRepository;
        this.repairRecordRepository = repairRecordRepository;
        this.stateService = stateService;
    }

    /** GET /api/portal/equipment —— 设备分页列表 */
    public PageResult<Map<String, Object>> pageEquipment(Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        String name = ValueUtils.str(query, "name");
        String status = ValueUtils.str(query, "status");
        String brand = ValueUtils.str(query, "brand");
        String location = ValueUtils.str(query, "location");
        Long categoryId = ValueUtils.longOf(query, "categoryId");

        Specification<Equipment> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("deleted"), 0));
            if (name != null && !name.isBlank()) {
                predicates.add(cb.like(root.get("name"), "%" + name + "%"));
            }
            if (brand != null && !brand.isBlank()) {
                predicates.add(cb.like(root.get("brand"), "%" + brand + "%"));
            }
            if (location != null && !location.isBlank()) {
                predicates.add(cb.like(root.get("location"), "%" + location + "%"));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("categoryId"), categoryId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(Math.max(0, page - 1), size, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<Equipment> result = equipmentRepository.findAll(spec, pageable);
        List<Map<String, Object>> list = result.getContent().stream().map(this::toListMap).toList();

        // 状态筛选在内存完成（对外状态需按聚合规则计算，无法直接走 SQL）
        if (status != null && !status.isBlank()) {
            final String filter = status;
            list = list.stream().filter(item -> filter.equals(item.get("status"))).toList();
        }

        return PageResult.of(list,
                status == null || status.isBlank() ? result.getTotalElements() : list.size(),
                page, size);
    }

    /** GET /api/portal/equipment/{id} —— 设备详情 */
    public Map<String, Object> equipmentDetail(Long id) {
        Equipment equipment = equipmentRepository.findById(id)
                .filter(e -> e.getDeleted() == null || e.getDeleted() == 0)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "设备不存在"));
        Map<String, Object> map = toDetailMap(equipment);
        Map<String, Object> breakdown = stateService.inventoryBreakdown(equipment);
        map.put("availableQuantity", breakdown.get("availableQuantity"));
        map.put("borrowingQuantity", breakdown.get("borrowingQuantity"));
        map.put("returnVerifyQuantity", breakdown.get("returnVerifyQuantity"));
        map.put("repairRecords", repairRecordRepository.findByEquipmentIdOrderByIdDesc(id).stream()
                .map(repair -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", repair.getId());
                    item.put("status", repair.getStatus());
                    item.put("reason", repair.getReason());
                    item.put("repairResult", repair.getRepairResult());
                    item.put("repairTime", DateTimeUtil.format(repair.getRepairTime()));
                    item.put("createTime", DateTimeUtil.format(repair.getCreateTime()));
                    return item;
                })
                .toList());
        return map;
    }

    /** POST /api/admin/equipment —— 新增设备 */
    @Transactional
    public Map<String, Object> createEquipment(Map<String, Object> body) {
        String equipmentNo = ValueUtils.str(body, "equipmentNo");
        String name = ValueUtils.str(body, "name");
        if (equipmentNo == null || equipmentNo.isBlank() || name == null || name.isBlank()) {
            throw new BizException(PARAM_ERROR_CODE, "设备编号与名称不能为空");
        }
        if (equipmentRepository.existsByEquipmentNo(equipmentNo)) {
            throw new BizException(NO_EXISTS_CODE, "设备编号已存在");
        }
        Equipment equipment = applyBody(new Equipment(), body);
        equipment.setDeleted(0);
        equipment = equipmentRepository.save(equipment);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", equipment.getId());
        return data;
    }

    /** PUT /api/admin/equipment/{id} —— 编辑设备（编号不可改） */
    @Transactional
    public void updateEquipment(Long id, Map<String, Object> body) {
        Equipment equipment = equipmentRepository.findById(id)
                .filter(e -> e.getDeleted() == null || e.getDeleted() == 0)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "设备不存在"));
        applyBody(equipment, body);
        equipmentRepository.save(equipment);
    }

    /** DELETE /api/admin/equipment/{id} —— 删除/报废（type=scrap|delete；存在未归还借用返回 1102） */
    @Transactional
    public void deleteEquipment(Long id, String type) {
        Equipment equipment = equipmentRepository.findById(id)
                .filter(e -> e.getDeleted() == null || e.getDeleted() == 0)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "设备不存在"));
        if (hasUnreturnedBorrowing(id)) {
            throw new BizException(1102, "设备已存在未归还借用");
        }
        if ("scrap".equals(type)) {
            equipment.setStatus(EquipmentStatus.SCRAPPED);
        } else {
            equipment.setDeleted(1);
        }
        equipmentRepository.save(equipment);
    }

    /** POST /api/admin/equipment/import —— 批量导入（JSON items 数组，Excel 解析可后续接入 POI） */
    @Transactional
    public Map<String, Object> importEquipment(Map<String, Object> body) {
        Object raw = body == null ? null : body.get("items");
        int successCount = 0;
        int failCount = 0;
        List<String> errors = new ArrayList<>();
        if (raw instanceof List<?> items) {
            int row = 1;
            for (Object item : items) {
                if (!(item instanceof Map<?, ?> map)) {
                    failCount++;
                    errors.add("第" + row + "行：格式错误");
                    row++;
                    continue;
                }
                try {
                    Map<String, Object> fieldMap = toStringMap(map);
                    String equipmentNo = ValueUtils.str(fieldMap, "equipmentNo");
                    if (equipmentNo == null || equipmentNo.isBlank() || equipmentRepository.existsByEquipmentNo(equipmentNo)) {
                        throw new BizException(NO_EXISTS_CODE, "设备编号重复");
                    }
                    Equipment equipment = applyBody(new Equipment(), fieldMap);
                    equipment.setDeleted(0);
                    equipmentRepository.save(equipment);
                    successCount++;
                } catch (BizException e) {
                    failCount++;
                    errors.add("第" + row + "行：" + e.getMessage());
                }
                row++;
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("successCount", successCount);
        data.put("failCount", failCount);
        data.put("errors", errors);
        return data;
    }

    /** GET /api/admin/equipment/export —— 导出台账（CSV 内容，由 Controller 写响应） */
    public String exportEquipment(Map<String, Object> query) {
        StringJoiner csv = new StringJoiner("\r\n");
        csv.add("设备编号,名称,型号,品牌,分类ID,状态,库存数量,存放位置");
        List<Equipment> all = equipmentRepository.findByDeleted(0);
        for (Equipment equipment : all) {
            String displayStatus = displayStatus(equipment);
            csv.add(String.join(",",
                    nullSafe(equipment.getEquipmentNo()),
                    nullSafe(equipment.getName()),
                    nullSafe(equipment.getModel()),
                    nullSafe(equipment.getBrand()),
                    equipment.getCategoryId() == null ? "" : String.valueOf(equipment.getCategoryId()),
                    nullSafe(displayStatus),
                    equipment.getStockQuantity() == null ? "0" : String.valueOf(equipment.getStockQuantity()),
                    nullSafe(equipment.getLocation())));
        }
        return csv.toString();
    }

    /** GET /api/admin/equipment/status —— 状态分布/看板（按聚合规则统计） */
    public Map<String, Object> equipmentStatusBoard() {
        Map<String, Object> data = new LinkedHashMap<>();
        List<Equipment> all = equipmentRepository.findByDeleted(0);
        long total = 0;
        for (String status : Arrays.asList(EquipmentStatus.IN_STOCK, EquipmentStatus.BORROWED,
                EquipmentStatus.RETURN_VERIFY_PENDING, EquipmentStatus.REPAIRING,
                EquipmentStatus.MAINTENANCE, EquipmentStatus.SCRAPPED)) {
            final String filter = status;
            long count = all.stream().filter(equipment -> filter.equals(displayStatus(equipment))).count();
            data.put(status, count);
            total += count;
        }
        data.put("total", total);
        return data;
    }

    /**
     * 设备对外展示状态：显式维修/维护/报废状态优先；
     * 否则按聚合规则（存在归还待验核→RETURN_VERIFY_PENDING，存在借用中→BORROWED，否则→IN_STOCK）。
     */
    private String displayStatus(Equipment equipment) {
        String stored = equipment.getStatus();
        if (EquipmentStatus.REPAIRING.equals(stored)
                || EquipmentStatus.MAINTENANCE.equals(stored)
                || EquipmentStatus.SCRAPPED.equals(stored)) {
            return stored;
        }
        return stateService.aggregateStatus(equipment.getId());
    }

    private boolean hasUnreturnedBorrowing(Long equipmentId) {
        // 与聚合规则一致：存在借用中或归还待验核即视为有未归还借用
        return stateService.aggregateStatus(equipmentId) != EquipmentStatus.IN_STOCK;
    }

    private Equipment applyBody(Equipment equipment, Map<String, Object> body) {
        if (equipment.getId() == null) {
            // 仅新增时可设置编号
            String equipmentNo = ValueUtils.str(body, "equipmentNo");
            if (equipmentNo != null) {
                equipment.setEquipmentNo(equipmentNo);
            }
        }
        equipment.setName(ValueUtils.str(body, "name", equipment.getName()));
        equipment.setModel(ValueUtils.str(body, "model", equipment.getModel()));
        equipment.setBrand(ValueUtils.str(body, "brand", equipment.getBrand()));
        Long categoryId = ValueUtils.longOf(body, "categoryId");
        if (categoryId != null) {
            equipment.setCategoryId(categoryId);
        }
        equipment.setSerialNo(ValueUtils.str(body, "serialNo", equipment.getSerialNo()));
        String purchaseDate = ValueUtils.str(body, "purchaseDate");
        if (purchaseDate != null) {
            equipment.setPurchaseDate(DateTimeUtil.parseDate(purchaseDate));
        }
        if (body.containsKey("price") && body.get("price") != null) {
            equipment.setPrice(new java.math.BigDecimal(body.get("price").toString()));
        }
        equipment.setLocation(ValueUtils.str(body, "location", equipment.getLocation()));
        equipment.setImageUrl(ValueUtils.str(body, "imageUrl", equipment.getImageUrl()));
        String status = ValueUtils.str(body, "status");
        if (status != null && !status.isBlank()) {
            equipment.setStatus(status);
        }
        Integer stockQuantity = ValueUtils.intOf(body, "stockQuantity", null);
        if (stockQuantity != null) {
            equipment.setStockQuantity(Math.max(1, stockQuantity));
        }
        equipment.setQrCode(ValueUtils.str(body, "qrCode", equipment.getQrCode()));
        equipment.setRemark(ValueUtils.str(body, "remark", equipment.getRemark()));
        return equipment;
    }

    private Map<String, Object> toListMap(Equipment equipment) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", equipment.getId());
        map.put("equipmentNo", equipment.getEquipmentNo());
        map.put("name", equipment.getName());
        map.put("model", equipment.getModel());
        map.put("brand", equipment.getBrand());
        map.put("categoryId", equipment.getCategoryId());
        map.put("status", displayStatus(equipment));
        map.put("stockQuantity", equipment.getStockQuantity());
        Map<String, Object> breakdown = stateService.inventoryBreakdown(equipment);
        map.put("availableQuantity", breakdown.get("availableQuantity"));
        map.put("borrowingQuantity", breakdown.get("borrowingQuantity"));
        map.put("returnVerifyQuantity", breakdown.get("returnVerifyQuantity"));
        map.put("location", equipment.getLocation());
        map.put("imageUrl", equipment.getImageUrl());
        return map;
    }

    private Map<String, Object> toDetailMap(Equipment equipment) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", equipment.getId());
        map.put("equipmentNo", equipment.getEquipmentNo());
        map.put("name", equipment.getName());
        map.put("model", equipment.getModel());
        map.put("brand", equipment.getBrand());
        map.put("categoryId", equipment.getCategoryId());
        if (equipment.getCategoryId() != null) {
            categoryRepository.findById(equipment.getCategoryId())
                    .map(EquipmentCategory::getCategoryName)
                    .ifPresent(categoryName -> map.put("categoryName", categoryName));
        }
        map.put("serialNo", equipment.getSerialNo());
        map.put("purchaseDate", DateTimeUtil.format(equipment.getPurchaseDate()));
        map.put("price", equipment.getPrice());
        map.put("location", equipment.getLocation());
        map.put("imageUrl", equipment.getImageUrl());
        map.put("status", displayStatus(equipment));
        map.put("stockQuantity", equipment.getStockQuantity());
        map.put("qrCode", equipment.getQrCode());
        map.put("remark", equipment.getRemark());
        map.put("createTime", DateTimeUtil.format(equipment.getCreateTime()));
        map.put("updateTime", DateTimeUtil.format(equipment.getUpdateTime()));
        return map;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toStringMap(Map<?, ?> map) {
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, value) -> result.put(String.valueOf(key), value));
        return result;
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}