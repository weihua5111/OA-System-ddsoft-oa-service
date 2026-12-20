package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.CategoryAttrSaveDTO;
import org.flowengine.asset.application.dto.CategorySaveDTO;
import org.flowengine.asset.application.dto.StatusDTO;
import org.flowengine.asset.application.vo.CategoryAttrVO;
import org.flowengine.asset.application.vo.CategoryVO;
import org.flowengine.asset.domain.enums.AttrType;
import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.asset.domain.model.entity.CategoryAttr;
import org.flowengine.asset.domain.model.query.CategoryQuery;
import org.flowengine.asset.domain.model.repository.AssetCategoryRepository;
import org.flowengine.asset.domain.model.repository.CategoryAttrRepository;
import org.flowengine.asset.domain.service.CategoryPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 分类与属性模板编排。20261219-chenweihua：树与子树都从一次 findAll 在内存组装，
 * 递归查库会让分类页和台账筛选随层级线性放大查询次数。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class CategoryAppService {

    private final AssetCategoryRepository categoryRepository;
    private final CategoryAttrRepository attrRepository;
    private final AssetLogWriter logWriter;

    public List<CategoryVO> tree(AssetContext ctx) {
        List<AssetCategory> all = categoryRepository.findAll(ctx.tenantId(), new CategoryQuery(null, null, null));
        Map<Long, List<AssetCategory>> children = new LinkedHashMap<>();
        Set<Long> ids = new HashSet<>();
        for (AssetCategory category : all) {
            ids.add(category.getId());
            children.computeIfAbsent(parent(category), k -> new ArrayList<>()).add(category);
        }
        List<AssetCategory> roots = all.stream()
                .filter(c -> parent(c) == null || !ids.contains(parent(c)))
                .toList();
        return roots.stream().map(root -> toTree(root, children)).toList();
    }

    /** 台账筛选复用：含自身的子树 ID 集合，一次取回后在内存展开 */
    public List<Long> subtreeIds(AssetContext ctx, Long categoryId) {
        if (categoryId == null) {
            return List.of();
        }
        List<AssetCategory> all = categoryRepository.findAll(ctx.tenantId(), new CategoryQuery(null, null, null));
        Map<Long, List<AssetCategory>> children = new LinkedHashMap<>();
        for (AssetCategory category : all) {
            children.computeIfAbsent(parent(category), k -> new ArrayList<>()).add(category);
        }
        List<Long> result = new ArrayList<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(categoryId);
        while (!queue.isEmpty()) {
            Long current = queue.removeFirst();
            result.add(current);
            for (AssetCategory child : children.getOrDefault(current, List.of())) {
                queue.addLast(child.getId());
            }
        }
        return result;
    }

    public CategoryVO add(AssetContext ctx, CategorySaveDTO dto) {
        requireText(dto.categoryCode(), "分类编码");
        requireText(dto.categoryName(), "分类名称");
        long parentId = parseParent(dto.parentId());
        AssetCategory parent = null;
        if (parentId != 0L) {
            parent = require(parentId);
            CategoryPolicy.assertLeaf(parent);
            parent.setIsLeaf("0");
            categoryRepository.save(parent);
        }
        AssetCategory category = new AssetCategory();
        category.setTenantId(ctx.tenantId());
        category.setCategoryCode(dto.categoryCode());
        category.setCategoryName(dto.categoryName());
        category.setParentId(parentId);
        category.setLevel(parent == null ? 1 : CategoryPolicy.childLevel(parent.getLevel()));
        category.setGbCode(dto.gbCode());
        category.setDefaultDepreciationMethod(dto.defaultDepreciationMethod());
        category.setDefaultUsefulLife(dto.defaultUsefulLife());
        category.setDefaultSalvageRate(dto.salvageRateValue());
        category.setCodePrefix(dto.codePrefix());
        category.setIsFixedAsset(defaultFlag(dto.isFixedAsset(), "1"));
        category.setIsItAsset(defaultFlag(dto.isItAsset(), "0"));
        category.setSortOrder(dto.sortOrder() == null ? 0 : dto.sortOrder());
        category.setRemark(dto.remark());
        category.setCreateBy(ctx.userId());
        category.setCreateTime(java.time.LocalDateTime.now());
        AssetCategory saved = categoryRepository.save(category);
        logWriter.audit(ctx, "fe_asset_category", saved.getId(), "ADD", Map.of(), fields(saved));
        return MasterDataAssembler.category(saved);
    }

    public CategoryVO update(AssetContext ctx, String id, CategorySaveDTO dto) {
        AssetCategory category = require(AssetIds.parse(id));
        if (dto.categoryCode() != null && !dto.categoryCode().equals(category.getCategoryCode())) {
            throw new ServiceException("[ASSET_008] 分类编码创建后不可修改");
        }
        Map<String, Object> before = fields(category);
        requireText(dto.categoryName(), "分类名称");
        category.setCategoryName(dto.categoryName());
        category.setGbCode(dto.gbCode());
        category.setDefaultDepreciationMethod(dto.defaultDepreciationMethod());
        category.setDefaultUsefulLife(dto.defaultUsefulLife());
        category.setDefaultSalvageRate(dto.salvageRateValue());
        category.setCodePrefix(dto.codePrefix());
        category.setIsFixedAsset(defaultFlag(dto.isFixedAsset(), category.getIsFixedAsset()));
        category.setIsItAsset(defaultFlag(dto.isItAsset(), category.getIsItAsset()));
        category.setSortOrder(dto.sortOrder() == null ? 0 : dto.sortOrder());
        category.setRemark(dto.remark());
        category.setRevision(dto.revision());
        category.setUpdateBy(ctx.userId());
        category.setUpdateTime(java.time.LocalDateTime.now());
        AssetCategory saved = categoryRepository.save(category);
        logWriter.audit(ctx, "fe_asset_category", saved.getId(), "UPDATE", before, fields(saved));
        return MasterDataAssembler.category(saved);
    }

    public CategoryVO status(AssetContext ctx, String id, StatusDTO dto) {
        AssetCategory category = require(AssetIds.parse(id));
        CategoryPolicy.normalizeStatus(dto.status());
        if ("1".equals(dto.status())) {
            CategoryPolicy.assertCanDisable(category,
                    categoryRepository.countAssets(ctx.tenantId(), subtreeIds(ctx, category.getId())));
        }
        Map<String, Object> before = fields(category);
        category.setStatus(dto.status());
        category.setUpdateBy(ctx.userId());
        category.setUpdateTime(java.time.LocalDateTime.now());
        AssetCategory saved = categoryRepository.save(category);
        logWriter.audit(ctx, "fe_asset_category", saved.getId(), "STATUS", before, fields(saved));
        return MasterDataAssembler.category(saved);
    }

    public void remove(AssetContext ctx, String id) {
        AssetCategory category = require(AssetIds.parse(id));
        CategoryPolicy.assertCanRemove(
                categoryRepository.countChildren(ctx.tenantId(), category.getId()),
                categoryRepository.countAssets(ctx.tenantId(), subtreeIds(ctx, category.getId())));
        categoryRepository.logicalDeleteById(category.getId());
        logWriter.audit(ctx, "fe_asset_category", category.getId(), "REMOVE", fields(category), Map.of());
    }

    public List<CategoryAttrVO> attrs(AssetContext ctx, String id) {
        return attrRepository.findByCategoryId(ctx.tenantId(), AssetIds.parse(id)).stream()
                .map(MasterDataAssembler::attr).toList();
    }

    public CategoryAttrVO addAttr(AssetContext ctx, String id, CategoryAttrSaveDTO dto) {
        Long categoryId = AssetIds.parse(id);
        CategoryPolicy.assertLeaf(require(categoryId));
        requireText(dto.attrKey(), "属性键");
        requireText(dto.attrName(), "属性名称");
        if (!AttrType.isValid(dto.attrType())) {
            throw new ServiceException("[ASSET_001] 属性类型非法");
        }
        boolean duplicate = attrRepository.findByCategoryId(ctx.tenantId(), categoryId).stream()
                .anyMatch(attr -> dto.attrKey().equals(attr.getAttrKey()));
        if (duplicate) {
            throw new ServiceException("[ASSET_008] 属性键在同一分类下已存在");
        }
        CategoryAttr attr = new CategoryAttr();
        attr.setTenantId(ctx.tenantId());
        attr.setCategoryId(categoryId);
        attr.setAttrKey(dto.attrKey());
        attr.setAttrName(dto.attrName());
        attr.setAttrType(dto.attrType());
        attr.setOptions(dto.options());
        attr.setIsRequired(defaultFlag(dto.isRequired(), "0"));
        attr.setDefaultValue(dto.defaultValue());
        attr.setValidationRule(dto.validationRule());
        attr.setUnit(dto.unit());
        attr.setIsSearchable(defaultFlag(dto.isSearchable(), "0"));
        attr.setIsUnique(defaultFlag(dto.isUnique(), "0"));
        attr.setSortOrder(dto.sortOrder() == null ? 0 : dto.sortOrder());
        attr.setCreateBy(ctx.userId());
        attr.setCreateTime(java.time.LocalDateTime.now());
        CategoryAttr saved = attrRepository.save(attr);
        logWriter.audit(ctx, "fe_asset_category_attr", saved.getId(), "ADD", Map.of(), fields(saved));
        return MasterDataAssembler.attr(saved);
    }

    public CategoryAttrVO updateAttr(AssetContext ctx, String attrId, CategoryAttrSaveDTO dto) {
        CategoryAttr attr = attrRepository.findById(AssetIds.parse(attrId))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 属性模板不存在"));
        if (dto.attrKey() != null && !dto.attrKey().equals(attr.getAttrKey())) {
            throw new ServiceException("[ASSET_008] 属性键创建后不可修改");
        }
        if (dto.attrType() != null && !dto.attrType().equals(attr.getAttrType())) {
            throw new ServiceException("[ASSET_008] 属性类型创建后不可修改");
        }
        Map<String, Object> before = fields(attr);
        attr.setAttrName(dto.attrName());
        attr.setOptions(dto.options());
        attr.setIsRequired(defaultFlag(dto.isRequired(), attr.getIsRequired()));
        attr.setDefaultValue(dto.defaultValue());
        attr.setValidationRule(dto.validationRule());
        attr.setUnit(dto.unit());
        attr.setIsSearchable(defaultFlag(dto.isSearchable(), attr.getIsSearchable()));
        attr.setIsUnique(defaultFlag(dto.isUnique(), attr.getIsUnique()));
        attr.setSortOrder(dto.sortOrder() == null ? 0 : dto.sortOrder());
        attr.setRevision(dto.revision());
        attr.setUpdateBy(ctx.userId());
        attr.setUpdateTime(java.time.LocalDateTime.now());
        CategoryAttr saved = attrRepository.save(attr);
        logWriter.audit(ctx, "fe_asset_category_attr", saved.getId(), "UPDATE", before, fields(saved));
        return MasterDataAssembler.attr(saved);
    }

    private AssetCategory require(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 分类不存在或已删除"));
    }

    private Long parent(AssetCategory category) {
        return category.getParentId() == null ? 0L : category.getParentId();
    }

    private long parseParent(String parentId) {
        if (parentId == null || parentId.isBlank()) {
            throw new ServiceException("[ASSET_001] 父节点不能为空");
        }
        try {
            return Long.parseLong(parentId);
        } catch (NumberFormatException e) {
            throw new ServiceException("[ASSET_001] 父节点 ID 格式错误");
        }
    }

    private void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] " + name + "不能为空");
        }
    }

    private String defaultFlag(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private Map<String, Object> fields(AssetCategory category) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("categoryCode", category.getCategoryCode());
        fields.put("categoryName", category.getCategoryName());
        fields.put("status", category.getStatus());
        fields.put("isLeaf", category.getIsLeaf());
        fields.put("sortOrder", category.getSortOrder());
        return fields;
    }

    private Map<String, Object> fields(CategoryAttr attr) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("attrKey", attr.getAttrKey());
        fields.put("attrName", attr.getAttrName());
        fields.put("attrType", attr.getAttrType());
        fields.put("isRequired", attr.getIsRequired());
        fields.put("sortOrder", attr.getSortOrder());
        return fields;
    }

    private CategoryVO toTree(AssetCategory category, Map<Long, List<AssetCategory>> children) {
        CategoryVO vo = MasterDataAssembler.category(category);
        List<CategoryVO> nested = children.getOrDefault(category.getId(), List.of()).stream()
                .map(child -> toTree(child, children)).toList();
        vo.setChildren(nested);
        vo.setIsLeaf(nested.isEmpty() ? "1" : "0");
        return vo;
    }
}
