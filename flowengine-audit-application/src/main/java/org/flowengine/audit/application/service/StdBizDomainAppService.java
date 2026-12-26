package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.StdBizDomainCmd;
import org.flowengine.audit.application.dto.StdBizDomainNode;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.StdBizDomain;
import org.flowengine.audit.domain.model.query.StdBizDomainQuery;
import org.flowengine.audit.domain.repository.StdBizDomainRepository;
import org.flowengine.audit.domain.rule.StdTreeRule;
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
 * 业务领域树应用服务：树查询（含条目统计）、增改、启停、移动（子树路径平移）、删除保护、批量导入。
 */
@Service
@RequiredArgsConstructor
public class StdBizDomainAppService {

    private static final String ROOT = "0";

    private static final String ENABLE = "ENABLE";

    private static final String DISABLE = "DISABLE";

    private final StdBizDomainRepository domainRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    public List<StdBizDomainNode> tree(StdBizDomainQuery query) {
        List<StdBizDomain> all = domainRepository.listAll();
        Map<String, Long> subtreeCounts = subtreeItemCounts(all);
        Map<String, StdBizDomainNode> nodeMap = new LinkedHashMap<>();
        for (StdBizDomain d : all) {
            if (query != null && query.getLevel() != null && !query.getLevel().equals(d.getLevel())) {
                continue;
            }
            if (query != null && hasText(query.getStatus()) && !query.getStatus().equals(d.getStatus())) {
                continue;
            }
            if (query != null && hasText(query.getKeyword()) && !d.getName().contains(query.getKeyword().trim())) {
                continue;
            }
            StdBizDomainNode node = new StdBizDomainNode();
            node.setId(d.getId());
            node.setCode(d.getCode());
            node.setName(d.getName());
            node.setParentId(d.getParentId());
            node.setPath(d.getPath());
            node.setLevel(d.getLevel());
            node.setSort(d.getSort());
            node.setStatus(d.getStatus());
            node.setRemark(d.getRemark());
            node.setDomainOwnerId(d.getDomainOwnerId());
            node.setDomainOwnerName(d.getDomainOwnerName());
            long itemCount = subtreeCounts.getOrDefault(d.getId(), 0L);
            node.setItemCount(itemCount);
            node.setHandbookCount(itemCount > 0 ? 1 : 0);
            nodeMap.put(d.getId(), node);
        }
        List<StdBizDomainNode> roots = new ArrayList<>();
        for (StdBizDomainNode node : nodeMap.values()) {
            StdBizDomainNode parent = nodeMap.get(node.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        Comparator<StdBizDomainNode> order = Comparator.comparing(n -> n.getSort() == null ? 0 : n.getSort());
        sortTree(roots, order);
        return roots;
    }

    public StdBizDomainNode item(String id) {
        StdBizDomain entity = load(id);
        StdBizDomainNode node = new StdBizDomainNode();
        node.setId(entity.getId());
        node.setCode(entity.getCode());
        node.setName(entity.getName());
        node.setParentId(entity.getParentId());
        node.setPath(entity.getPath());
        node.setLevel(entity.getLevel());
        node.setSort(entity.getSort());
        node.setStatus(entity.getStatus());
        node.setRemark(entity.getRemark());
        node.setDomainOwnerId(entity.getDomainOwnerId());
        node.setDomainOwnerName(entity.getDomainOwnerName());
        Map<String, Long> directCounts = domainRepository.countItemsGroupByNode();
        long itemCount = directCounts.getOrDefault(entity.getId(), 0L);
        for (StdBizDomain child : domainRepository.listDescendants(entity.getPath() + "/")) {
            itemCount += directCounts.getOrDefault(child.getId(), 0L);
        }
        node.setItemCount(itemCount);
        node.setHandbookCount(itemCount > 0 ? 1 : 0);
        return node;
    }

    @Transactional
    public String create(StdBizDomainCmd cmd, String operator) {
        String name = requireName(cmd.name());
        String parentId = hasText(cmd.parentId()) ? cmd.parentId().trim() : ROOT;
        StdBizDomain parent = null;
        if (!ROOT.equals(parentId)) {
            parent = domainRepository.findById(parentId);
            if (parent == null) {
                throw new ServiceException("AUD-STD-404 上级领域节点不存在", 404);
            }
            StdTreeRule.assertLevel(parent.getLevel() + 1);
        }
        int level = parent == null ? 1 : parent.getLevel() + 1;
        if (domainRepository.existsName(parentId, name, null)) {
            throw new ServiceException("AUD-STD-409 同级下已存在同名节点：" + name, 409);
        }
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextBizDomain();
        if (domainRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-STD-409 节点编码已存在：" + code, 409);
        }
        StdBizDomain entity = new StdBizDomain();
        entity.setId(newId());
        entity.setCode(code);
        entity.setName(name);
        entity.setParentId(parentId);
        entity.setPath((parent == null ? "" : parent.getPath()) + "/" + entity.getId());
        entity.setLevel(level);
        entity.setSort(cmd.sort() == null ? 0 : cmd.sort());
        entity.setDomainOwnerId(cmd.domainOwnerId());
        entity.setDomainOwnerName(cmd.domainOwnerName());
        entity.setStatus(ENABLE);
        entity.setRemark(cmd.remark());
        stamp(entity, operator, true);
        domainRepository.insert(entity);
        opLogger.log("STD_BIZ_DOMAIN", "CREATE", entity.getId(), code, "新增业务领域节点：" + name, null, operator);
        return entity.getId();
    }

    @Transactional
    public void update(String id, StdBizDomainCmd cmd, String operator) {
        StdBizDomain entity = load(id);
        String name = requireName(cmd.name());
        if (domainRepository.existsName(entity.getParentId(), name, id)) {
            throw new ServiceException("AUD-STD-409 同级下已存在同名节点：" + name, 409);
        }
        entity.setName(name);
        entity.setSort(cmd.sort() == null ? entity.getSort() : cmd.sort());
        entity.setDomainOwnerId(cmd.domainOwnerId());
        entity.setDomainOwnerName(cmd.domainOwnerName());
        entity.setRemark(cmd.remark());
        stamp(entity, operator, false);
        domainRepository.update(entity);
        opLogger.log("STD_BIZ_DOMAIN", "UPDATE", id, entity.getCode(), "修改业务领域节点：" + name, null, operator);
    }

    @Transactional
    public void move(String id, String newParentIdRaw, String operator) {
        StdBizDomain entity = load(id);
        String newParentId = hasText(newParentIdRaw) ? newParentIdRaw.trim() : ROOT;
        if (newParentId.equals(entity.getParentId())) {
            return;
        }
        if (id.equals(newParentId)) {
            throw new ServiceException("AUD-STD-409 不能移动到自身之下", 409);
        }
        StdBizDomain newParent = null;
        if (!ROOT.equals(newParentId)) {
            newParent = domainRepository.findById(newParentId);
            if (newParent == null) {
                throw new ServiceException("AUD-STD-404 目标上级节点不存在", 404);
            }
            StdTreeRule.assertNoCycle(entity.getPath(), newParent.getPath());
        }
        List<StdBizDomain> descendants = domainRepository.listDescendants(entity.getPath() + "/");
        int subtreeHeight = 0;
        for (StdBizDomain d : descendants) {
            int depth = (d.getLevel() == null ? 0 : d.getLevel()) - entity.getLevel();
            subtreeHeight = Math.max(subtreeHeight, depth);
        }
        int newParentLevel = newParent == null ? 0 : newParent.getLevel();
        StdTreeRule.assertMoveFeasible(subtreeHeight, newParentLevel);
        int newLevel = newParentLevel + 1;
        String oldPath = entity.getPath();
        String newPath = (newParent == null ? "" : newParent.getPath()) + "/" + id;
        int levelDelta = newLevel - entity.getLevel();
        if (!descendants.isEmpty()) {
            domainRepository.shiftSubtree(oldPath + "/", newPath + "/", levelDelta);
        }
        entity.setParentId(newParentId);
        entity.setPath(newPath);
        entity.setLevel(newLevel);
        stamp(entity, operator, false);
        domainRepository.update(entity);
        opLogger.log("STD_BIZ_DOMAIN", "MOVE", id, entity.getCode(), "移动业务领域节点：" + oldPath + " -> " + newPath, null, operator);
    }

    @Transactional
    public void changeStatus(String id, String status, String operator) {
        if (!ENABLE.equals(status) && !DISABLE.equals(status)) {
            throw new ServiceException("AUD-STD-400 节点状态仅支持 ENABLE/DISABLE", 400);
        }
        StdBizDomain entity = load(id);
        entity.setStatus(status);
        stamp(entity, operator, false);
        domainRepository.update(entity);
        opLogger.log("STD_BIZ_DOMAIN", "STATUS", id, entity.getCode(), "节点状态变更为 " + status, null, operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        StdBizDomain entity = load(id);
        if (!domainRepository.listDescendants(entity.getPath() + "/").isEmpty()) {
            throw new ServiceException("AUD-STD-409 存在子节点，不能删除", 409);
        }
        if (domainRepository.countItemsByNode(id) > 0) {
            throw new ServiceException("AUD-STD-409 节点下已挂手册条目，不能删除", 409);
        }
        domainRepository.softDelete(id);
        opLogger.log("STD_BIZ_DOMAIN", "DELETE", id, entity.getCode(), "删除业务领域节点：" + entity.getName(), null, operator);
    }

    @Transactional
    public List<String> importNodes(List<StdBizDomainCmd> cmds, String operator) {
        List<String> ids = new ArrayList<>();
        if (cmds == null) {
            return ids;
        }
        for (StdBizDomainCmd cmd : cmds) {
            ids.add(create(cmd, operator));
        }
        return ids;
    }

    /**
     * 计算每个领域节点的子树条目数（含自身与全部后代）。
     * 直挂条目数一次分组聚合查出，子树汇总在内存按路径长度从深到浅并入父节点，避免逐节点回表造成 O(N²) 查询。
     */
    private Map<String, Long> subtreeItemCounts(List<StdBizDomain> all) {
        Map<String, Long> directCounts = domainRepository.countItemsGroupByNode();
        Map<String, Long> totals = new HashMap<>();
        Map<String, StdBizDomain> byId = new HashMap<>();
        for (StdBizDomain d : all) {
            byId.put(d.getId(), d);
            totals.put(d.getId(), directCounts.getOrDefault(d.getId(), 0L));
        }
        List<StdBizDomain> deepestFirst = new ArrayList<>(all);
        deepestFirst.sort(Comparator.comparingInt((StdBizDomain d) -> d.getPath() == null ? 0 : d.getPath().length()).reversed());
        for (StdBizDomain d : deepestFirst) {
            StdBizDomain parent = byId.get(d.getParentId());
            if (parent != null) {
                totals.merge(parent.getId(), totals.get(d.getId()), Long::sum);
            }
        }
        return totals;
    }

    private StdBizDomain load(String id) {
        StdBizDomain entity = domainRepository.findById(id);
        if (entity == null) {
            throw new ServiceException("AUD-STD-404 业务领域节点不存在", 404);
        }
        return entity;
    }

    private static String requireName(String name) {
        if (!hasText(name)) {
            throw new ServiceException("AUD-STD-400 节点名称不能为空", 400);
        }
        return name.trim();
    }

    private static void stamp(StdBizDomain entity, String operator, boolean creating) {
        LocalDateTime now = LocalDateTime.now();
        if (creating) {
            entity.setCreatedBy(operator);
            entity.setCreatedAt(now);
            entity.setVersion(1);
        }
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(now);
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static void sortTree(List<StdBizDomainNode> nodes, Comparator<StdBizDomainNode> order) {
        nodes.sort(order.thenComparing(n -> n.getCode() == null ? "" : n.getCode()));
        for (StdBizDomainNode node : nodes) {
            if (!node.getChildren().isEmpty()) {
                sortTree(node.getChildren(), order);
            }
        }
    }
}
