package com.example.labequipmentborrowingsystem.equipment.service;

import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.equipment.entity.EquipmentCategory;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentCategoryRepository;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 设备分类服务（M02）。
 * 分类为多级树形结构；删除分类前校验是否存在子级或挂靠设备。
 */
@Service
public class EquipmentCategoryService {

    private static final int PARAM_ERROR_CODE = 4000;
    private static final int NOT_FOUND_CODE = 4040;

    private final EquipmentCategoryRepository categoryRepository;
    private final EquipmentRepository equipmentRepository;

    public EquipmentCategoryService(EquipmentCategoryRepository categoryRepository,
                                    EquipmentRepository equipmentRepository) {
        this.categoryRepository = categoryRepository;
        this.equipmentRepository = equipmentRepository;
    }

    /** GET /api/portal/categories —— 分类树 */
    public List<Map<String, Object>> categoryTree() {
        List<EquipmentCategory> all = categoryRepository.findAllByOrderBySortNoAsc();
        Map<Long, Map<String, Object>> nodeMap = new LinkedHashMap<>();
        for (EquipmentCategory category : all) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", category.getId());
            node.put("parentId", category.getParentId());
            node.put("categoryName", category.getCategoryName());
            node.put("sortNo", category.getSortNo());
            node.put("children", new ArrayList<Map<String, Object>>());
            nodeMap.put(category.getId(), node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        // 保持种子数据顺序（parentId=0 为顶级）
        for (EquipmentCategory category : all) {
            Map<String, Object> node = nodeMap.get(category.getId());
            Long parentId = category.getParentId();
            Map<String, Object> parent = parentId == null ? null : nodeMap.get(parentId);
            if (parent == null) {
                roots.add(node);
            } else {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(node);
            }
        }
        return roots;
    }

    /** POST /api/admin/categories —— 新增分类 */
    @Transactional
    public Map<String, Object> createCategory(Map<String, Object> body) {
        String categoryName = ValueUtils.str(body, "categoryName");
        if (categoryName == null || categoryName.isBlank()) {
            throw new BizException(PARAM_ERROR_CODE, "分类名称不能为空");
        }
        EquipmentCategory category = new EquipmentCategory();
        category.setParentId(ValueUtils.intOf(body, "parentId", 0).longValue());
        category.setCategoryName(categoryName);
        category.setSortNo(ValueUtils.intOf(body, "sortNo", 0));
        category = categoryRepository.save(category);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", category.getId());
        return data;
    }

    /** PUT /api/admin/categories/{id} —— 编辑分类 */
    @Transactional
    public void updateCategory(Long id, Map<String, Object> body) {
        EquipmentCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "分类不存在"));
        String categoryName = ValueUtils.str(body, "categoryName");
        if (categoryName != null && !categoryName.isBlank()) {
            category.setCategoryName(categoryName);
        }
        Long parentId = ValueUtils.longOf(body, "parentId");
        if (parentId != null) {
            category.setParentId(parentId);
        }
        Integer sortNo = ValueUtils.intOf(body, "sortNo", null);
        if (sortNo != null) {
            category.setSortNo(sortNo);
        }
        categoryRepository.save(category);
    }

    /** DELETE /api/admin/categories/{id} —— 删除分类（有子级或设备时返回 4090） */
    @Transactional
    public void deleteCategory(Long id) {
        if (!categoryRepository.existsById(id)) {
            throw new BizException(NOT_FOUND_CODE, "分类不存在");
        }
        if (categoryRepository.existsByParentId(id)) {
            throw new BizException(4090, "该分类下存在子分类，无法删除");
        }
        if (equipmentRepository.countByCategoryId(id) > 0) {
            throw new BizException(4090, "该分类下存在设备，无法删除");
        }
        categoryRepository.deleteById(id);
    }
}