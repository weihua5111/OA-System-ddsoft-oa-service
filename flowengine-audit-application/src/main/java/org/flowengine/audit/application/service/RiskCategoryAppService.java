package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.RiskCategoryCmd;
import org.flowengine.audit.application.dto.RiskCategoryNode;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.RiskCategory;
import org.flowengine.audit.domain.model.enums.RiskDimension;
import org.flowengine.audit.domain.repository.RiskCategoryRepository;
import org.flowengine.audit.domain.repository.RiskRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 风险分类框架应用服务：树查询、增改、启停、移动（含子树路径平移）、删除（被引用/有子节点拒绝）。
 */
@Service
@RequiredArgsConstructor
public class RiskCategoryAppService {

    private static final String ROOT = "0";

    private static final int MAX_LEVEL = 3;

    private static final String ENABLE = "ENABLE";

    private static final String DISABLE = "DISABLE";

    private final RiskCategoryRepository categoryRepository;

    private final RiskRepository riskRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    public List<RiskCategoryNode> tree() {
        List<RiskCategory> all = categoryRepository.listAll();
        Map<String, RiskCategoryNode> nodeMap = new LinkedHashMap<>();
        for (RiskCategory c : all) {
            RiskCategoryNode node = new RiskCategoryNode();
            node.setId(c.getId());
            node.setCode(c.getCode());
            node.setName(c.getName());
            node.setDimension(c.getDimension());
            node.setDimensionName(RiskDimension.labelOf(c.getDimension()));
            node.setParentId(c.getParentId());
            node.setPath(c.getPath());
            node.setLevel(c.getLevel());
            node.setSort(c.getSort());
            node.setStatus(c.getStatus());
            node.setRemark(c.getRemark());
            node.setRiskCount(riskRepository.countByCategory(c.getId()));
            nodeMap.put(c.getId(), node);
        }
        List<RiskCategoryNode> roots = new ArrayList<>();
        for (RiskCategoryNode node : nodeMap.values()) {
            RiskCategoryNode parent = nodeMap.get(node.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        Comparator<RiskCategoryNode> order = Comparator.comparing(n -> n.getSort() == null ? 0 : n.getSort());
        sortTree(roots, order);
        return roots;
    }

    @Transactional
    public String create(RiskCategoryCmd cmd, String operator) {
        String name = requireName(cmd.name());
        String parentId = hasText(cmd.parentId()) ? cmd.parentId().trim() : ROOT;
        RiskCategory parent = null;
        if (!ROOT.equals(parentId)) {
            parent = categoryRepository.findById(parentId);
            if (parent == null) {
                throw new ServiceException("AUD-CAT-404 上级分类不存在", 404);
            }
            if (parent.getLevel() >= MAX_LEVEL) {
                throw new ServiceException("AUD-CAT-422 分类层级最多 " + MAX_LEVEL + " 级", 422);
            }
        }
        String dimension = parent == null ? cmd.dimension() : parent.getDimension();
        if (parent == null && RiskDimension.fromCode(dimension) == null) {
            throw new ServiceException("AUD-CAT-400 一级分类必须指定合法风险维度", 400);
        }
        if (categoryRepository.existsName(parentId, name, null)) {
            throw new ServiceException("AUD-CAT-409 同级分类下已存在同名分类：" + name, 409);
        }
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextCategory();
        if (categoryRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-CAT-409 分类编码已存在：" + code, 409);
        }
        RiskCategory entity = new RiskCategory();
        entity.setId(newId());
        entity.setCode(code);
        entity.setName(name);
        entity.setDimension(dimension);
        entity.setParentId(parentId);
        entity.setPath((parent == null ? "" : parent.getPath()) + "/" + entity.getId());
        entity.setLevel(parent == null ? 1 : parent.getLevel() + 1);
        entity.setSort(cmd.sort() == null ? 0 : cmd.sort());
        entity.setStatus(ENABLE);
        entity.setRemark(cmd.remark());
        stamp(entity, operator, true);
        categoryRepository.insert(entity);
        opLogger.log("CATEGORY", "CREATE", entity.getId(), code, "新增风险分类：" + name, null, operator);
        return entity.getId();
    }

    @Transactional
    public void update(String id, RiskCategoryCmd cmd, String operator) {
        RiskCategory entity = load(id);
        String name = requireName(cmd.name());
        if (categoryRepository.existsName(entity.getParentId(), name, id)) {
            throw new ServiceException("AUD-CAT-409 同级分类下已存在同名分类：" + name, 409);
        }
        if (entity.getLevel() != null && entity.getLevel() == 1 && hasText(cmd.dimension())
                && !cmd.dimension().equals(entity.getDimension())) {
            if (RiskDimension.fromCode(cmd.dimension()) == null) {
                throw new ServiceException("AUD-CAT-400 风险维度取值非法", 400);
            }
            boolean hasChild = !categoryRepository.listDescendants(entity.getPath() + "/").isEmpty();
            boolean hasRisk = riskRepository.countByCategory(id) > 0;
            if (hasChild || hasRisk) {
                throw new ServiceException("AUD-CAT-409 该分类下已挂子分类或风险，不能变更风险维度", 409);
            }
            entity.setDimension(cmd.dimension());
        }
        Map<String, Object> before = snapshot(entity);
        entity.setName(name);
        entity.setSort(cmd.sort() == null ? entity.getSort() : cmd.sort());
        entity.setRemark(cmd.remark());
        stamp(entity, operator, false);
        categoryRepository.update(entity);
        opLogger.log("CATEGORY", "UPDATE", id, entity.getCode(), "修改风险分类：" + name, Map.of("before", before, "after", snapshot(entity)), operator);
    }

    @Transactional
    public void changeStatus(String id, String status, String operator) {
        if (!ENABLE.equals(status) && !DISABLE.equals(status)) {
            throw new ServiceException("AUD-CAT-400 分类状态仅支持 ENABLE/DISABLE", 400);
        }
        RiskCategory entity = load(id);
        if (DISABLE.equals(status) && !categoryRepository.listDescendants(entity.getPath() + "/").isEmpty()) {
            long enabledChildren = categoryRepository.listDescendants(entity.getPath() + "/").stream()
                    .filter(c -> ENABLE.equals(c.getStatus())).count();
            if (enabledChildren > 0) {
                throw new ServiceException("AUD-CAT-409 存在启用中的子分类，请先停用子分类", 409);
            }
        }
        entity.setStatus(status);
        stamp(entity, operator, false);
        categoryRepository.update(entity);
        opLogger.log("CATEGORY", "STATUS", id, entity.getCode(), "分类状态变更为 " + status, null, operator);
    }

    @Transactional
    public void move(String id, String newParentIdRaw, String operator) {
        RiskCategory entity = load(id);
        String newParentId = hasText(newParentIdRaw) ? newParentIdRaw.trim() : ROOT;
        if (newParentId.equals(entity.getParentId())) {
            return;
        }
        if (id.equals(newParentId)) {
            throw new ServiceException("AUD-CAT-409 不能把分类移动到自身之下", 409);
        }
        RiskCategory newParent = null;
        if (!ROOT.equals(newParentId)) {
            newParent = categoryRepository.findById(newParentId);
            if (newParent == null) {
                throw new ServiceException("AUD-CAT-404 目标上级分类不存在", 404);
            }
            if (newParent.getPath().startsWith(entity.getPath() + "/") || newParent.getPath().equals(entity.getPath())) {
                throw new ServiceException("AUD-CAT-409 不能把分类移动到自己的子孙节点之下", 409);
            }
        }
        if (newParent != null && !newParent.getDimension().equals(entity.getDimension())) {
            throw new ServiceException("AUD-CAT-409 目标上级分类的风险维度与当前分类不一致", 409);
        }
        List<RiskCategory> descendants = categoryRepository.listDescendants(entity.getPath() + "/");
        int subtreeHeight = 0;
        for (RiskCategory d : descendants) {
            int depth = (d.getLevel() == null ? 0 : d.getLevel()) - entity.getLevel();
            subtreeHeight = Math.max(subtreeHeight, depth);
        }
        int newLevel = newParent == null ? 1 : newParent.getLevel() + 1;
        if (newLevel + subtreeHeight > MAX_LEVEL) {
            throw new ServiceException("AUD-CAT-422 移动后分类层级将超过 " + MAX_LEVEL + " 级", 422);
        }
        String oldPath = entity.getPath();
        String newPath = (newParent == null ? "" : newParent.getPath()) + "/" + id;
        int levelDelta = newLevel - entity.getLevel();
        if (!descendants.isEmpty()) {
            categoryRepository.shiftSubtree(oldPath + "/", newPath + "/", levelDelta);
        }
        entity.setParentId(newParentId);
        entity.setPath(newPath);
        entity.setLevel(newLevel);
        stamp(entity, operator, false);
        categoryRepository.update(entity);
        opLogger.log("CATEGORY", "MOVE", id, entity.getCode(), "移动风险分类：" + oldPath + " -> " + newPath, null, operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        RiskCategory entity = load(id);
        if (!categoryRepository.listDescendants(entity.getPath() + "/").isEmpty()) {
            throw new ServiceException("AUD-CAT-409 存在子分类，不能删除", 409);
        }
        if (riskRepository.countByCategory(id) > 0) {
            throw new ServiceException("AUD-CAT-409 分类下已挂风险，不能删除", 409);
        }
        categoryRepository.softDelete(id);
        opLogger.log("CATEGORY", "DELETE", id, entity.getCode(), "删除风险分类：" + entity.getName(), snapshot(entity), operator);
    }

    private RiskCategory load(String id) {
        RiskCategory entity = categoryRepository.findById(id);
        if (entity == null) {
            throw new ServiceException("AUD-CAT-404 风险分类不存在", 404);
        }
        return entity;
    }

    private static String requireName(String name) {
        if (!hasText(name)) {
            throw new ServiceException("AUD-CAT-400 分类名称不能为空", 400);
        }
        return name.trim();
    }

    private static void stamp(RiskCategory entity, String operator, boolean creating) {
        LocalDateTime now = LocalDateTime.now();
        if (creating) {
            entity.setCreatedBy(operator);
            entity.setCreatedAt(now);
            entity.setVersion(1);
        }
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(now);
    }

    private static Map<String, Object> snapshot(RiskCategory entity) {
        Map<String, Object> map = new HashMap<>();
        map.put("code", entity.getCode());
        map.put("name", entity.getName());
        map.put("dimension", entity.getDimension());
        map.put("parentId", entity.getParentId());
        map.put("status", entity.getStatus());
        return map;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static void sortTree(List<RiskCategoryNode> nodes, Comparator<RiskCategoryNode> order) {
        nodes.sort(order.thenComparing(n -> n.getCode() == null ? "" : n.getCode()));
        for (RiskCategoryNode node : nodes) {
            if (!node.getChildren().isEmpty()) {
                sortTree(node.getChildren(), order);
            }
        }
    }
}