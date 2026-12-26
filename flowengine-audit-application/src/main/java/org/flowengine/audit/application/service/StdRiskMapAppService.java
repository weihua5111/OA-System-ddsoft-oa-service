package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.StdRiskMapCmd;
import org.flowengine.audit.application.dto.StdRiskMapNode;
import org.flowengine.audit.application.dto.StdRiskSyncResult;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.entity.RiskCategory;
import org.flowengine.audit.domain.model.entity.StdRiskMap;
import org.flowengine.audit.domain.model.query.StdRiskMapQuery;
import org.flowengine.audit.domain.repository.RiskCategoryRepository;
import org.flowengine.audit.domain.repository.RiskRepository;
import org.flowengine.audit.domain.repository.StdRiskMapRepository;
import org.flowengine.audit.domain.rule.RiskSyncRule;
import org.flowengine.audit.domain.rule.StdTreeRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 四级风险地图应用服务：树维护、层级移动、来源 / 业务落点检索、一键纳入风险库（幂等）。
 */
@Service
@RequiredArgsConstructor
public class StdRiskMapAppService {

    private static final String ROOT = "0";

    private static final String ACTIVE = "ACTIVE";

    private static final String DRAFT = "DRAFT";

    private static final String OBSOLETE = "OBSOLETE";

    private static final String SYNC_SOURCE_TYPE = "STD_RISK_MAP";

    private final StdRiskMapRepository riskMapRepository;

    private final RiskRepository riskRepository;

    private final RiskCategoryRepository categoryRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    public List<StdRiskMapNode> tree(StdRiskMapQuery query) {
        List<StdRiskMap> all = riskMapRepository.listAll();
        Map<String, StdRiskMapNode> nodeMap = new LinkedHashMap<>();
        for (StdRiskMap n : all) {
            if (query != null && query.getLevel() != null && !query.getLevel().equals(n.getLevel())) {
                continue;
            }
            if (query != null && hasText(query.getSourceType()) && !query.getSourceType().equals(n.getSourceType())) {
                continue;
            }
            if (query != null && hasText(query.getStatus()) && !query.getStatus().equals(n.getStatus())) {
                continue;
            }
            if (query != null && hasText(query.getBizNodeId()) && !query.getBizNodeId().equals(n.getBizNodeId())) {
                continue;
            }
            if (query != null && hasText(query.getKeyword()) && !n.getName().contains(query.getKeyword().trim())) {
                continue;
            }
            StdRiskMapNode node = new StdRiskMapNode();
            node.setId(n.getId());
            node.setCode(n.getCode());
            node.setName(n.getName());
            node.setParentId(n.getParentId());
            node.setPath(n.getPath());
            node.setLevel(n.getLevel());
            node.setSourceType(n.getSourceType());
            node.setSourceRaw(n.getSourceRaw());
            node.setBizNodeId(n.getBizNodeId());
            node.setDescription(n.getDescription());
            node.setRiskId(n.getRiskId());
            node.setStatus(n.getStatus());
            node.setSort(n.getSort());
            node.setRemark(n.getRemark());
            nodeMap.put(n.getId(), node);
        }
        List<StdRiskMapNode> roots = new ArrayList<>();
        for (StdRiskMapNode node : nodeMap.values()) {
            StdRiskMapNode parent = nodeMap.get(node.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        Comparator<StdRiskMapNode> order = Comparator.comparing(n -> n.getSort() == null ? 0 : n.getSort());
        sortTree(roots, order);
        return roots;
    }

    public StdRiskMapNode node(String id) {
        StdRiskMap entity = load(id);
        StdRiskMapNode node = new StdRiskMapNode();
        node.setId(entity.getId());
        node.setCode(entity.getCode());
        node.setName(entity.getName());
        node.setParentId(entity.getParentId());
        node.setPath(entity.getPath());
        node.setLevel(entity.getLevel());
        node.setSourceType(entity.getSourceType());
        node.setSourceRaw(entity.getSourceRaw());
        node.setBizNodeId(entity.getBizNodeId());
        node.setDescription(entity.getDescription());
        node.setRiskId(entity.getRiskId());
        node.setStatus(entity.getStatus());
        node.setSort(entity.getSort());
        node.setRemark(entity.getRemark());
        return node;
    }

    @Transactional
    public String create(StdRiskMapCmd cmd, String operator) {
        String name = requireName(cmd.name());
        String parentId = hasText(cmd.parentId()) ? cmd.parentId().trim() : ROOT;
        StdRiskMap parent = null;
        if (!ROOT.equals(parentId)) {
            parent = riskMapRepository.findById(parentId);
            if (parent == null) {
                throw new ServiceException("AUD-STD-404 上级风险节点不存在", 404);
            }
            StdTreeRule.assertLevel(parent.getLevel() + 1);
        }
        int level = parent == null ? 1 : parent.getLevel() + 1;
        if (riskMapRepository.existsName(parentId, name, null)) {
            throw new ServiceException("AUD-STD-409 同级下已存在同名风险节点：" + name, 409);
        }
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextRiskMap();
        if (riskMapRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-STD-409 风险节点编码已存在：" + code, 409);
        }
        StdRiskMap entity = new StdRiskMap();
        entity.setId(newId());
        entity.setCode(code);
        entity.setName(name);
        entity.setParentId(parentId);
        entity.setPath((parent == null ? "" : parent.getPath()) + "/" + entity.getId());
        entity.setLevel(level);
        entity.setSourceType(hasText(cmd.sourceType()) ? cmd.sourceType() : "OTHER");
        entity.setSourceRaw(cmd.sourceRaw());
        entity.setBizNodeId(cmd.bizNodeId());
        entity.setDescription(cmd.description());
        entity.setStatus(ACTIVE);
        entity.setSort(cmd.sort() == null ? 0 : cmd.sort());
        entity.setRemark(cmd.remark());
        stamp(entity, operator, true);
        riskMapRepository.insert(entity);
        opLogger.log("STD_RISK_MAP", "CREATE", entity.getId(), code, "新增风险地图节点：" + name, null, operator);
        return entity.getId();
    }

    @Transactional
    public void update(String id, StdRiskMapCmd cmd, String operator) {
        StdRiskMap entity = load(id);
        String name = requireName(cmd.name());
        if (riskMapRepository.existsName(entity.getParentId(), name, id)) {
            throw new ServiceException("AUD-STD-409 同级下已存在同名风险节点：" + name, 409);
        }
        entity.setName(name);
        entity.setSourceType(hasText(cmd.sourceType()) ? cmd.sourceType() : entity.getSourceType());
        entity.setSourceRaw(cmd.sourceRaw());
        entity.setBizNodeId(cmd.bizNodeId());
        entity.setDescription(cmd.description());
        entity.setSort(cmd.sort() == null ? entity.getSort() : cmd.sort());
        entity.setRemark(cmd.remark());
        stamp(entity, operator, false);
        riskMapRepository.update(entity);
        opLogger.log("STD_RISK_MAP", "UPDATE", id, entity.getCode(), "修改风险地图节点：" + name, null, operator);
    }

    @Transactional
    public void move(String id, String newParentIdRaw, String operator) {
        StdRiskMap entity = load(id);
        String newParentId = hasText(newParentIdRaw) ? newParentIdRaw.trim() : ROOT;
        if (newParentId.equals(entity.getParentId())) {
            return;
        }
        if (id.equals(newParentId)) {
            throw new ServiceException("AUD-STD-409 不能移动到自身之下", 409);
        }
        StdRiskMap newParent = null;
        if (!ROOT.equals(newParentId)) {
            newParent = riskMapRepository.findById(newParentId);
            if (newParent == null) {
                throw new ServiceException("AUD-STD-404 目标上级节点不存在", 404);
            }
            StdTreeRule.assertNoCycle(entity.getPath(), newParent.getPath());
        }
        List<StdRiskMap> descendants = riskMapRepository.listDescendants(entity.getPath() + "/");
        int subtreeHeight = 0;
        for (StdRiskMap d : descendants) {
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
            riskMapRepository.shiftSubtree(oldPath + "/", newPath + "/", levelDelta);
        }
        entity.setParentId(newParentId);
        entity.setPath(newPath);
        entity.setLevel(newLevel);
        stamp(entity, operator, false);
        riskMapRepository.update(entity);
        opLogger.log("STD_RISK_MAP", "MOVE", id, entity.getCode(), "移动风险节点：" + oldPath + " -> " + newPath, null, operator);
    }

    @Transactional
    public void changeStatus(String id, String status, String operator) {
        if (!DRAFT.equals(status) && !ACTIVE.equals(status) && !OBSOLETE.equals(status)) {
            throw new ServiceException("AUD-STD-400 风险节点状态仅支持 DRAFT/ACTIVE/OBSOLETE", 400);
        }
        StdRiskMap entity = load(id);
        entity.setStatus(status);
        stamp(entity, operator, false);
        riskMapRepository.update(entity);
        opLogger.log("STD_RISK_MAP", "STATUS", id, entity.getCode(), "风险节点状态变更为 " + status, null, operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        StdRiskMap entity = load(id);
        if (!riskMapRepository.listDescendants(entity.getPath() + "/").isEmpty()) {
            throw new ServiceException("AUD-STD-409 存在子节点，不能删除", 409);
        }
        if (RiskSyncRule.alreadySynced(entity.getRiskId())) {
            throw new ServiceException("AUD-STD-409 节点已纳入风险库，不能删除；请先解除风险关联", 409);
        }
        riskMapRepository.softDelete(id);
        opLogger.log("STD_RISK_MAP", "DELETE", id, entity.getCode(), "删除风险地图节点：" + entity.getName(), null, operator);
    }

    @Transactional
    public StdRiskSyncResult syncToRisk(String id, String operator) {
        StdRiskMap node = load(id);
        if (RiskSyncRule.alreadySynced(node.getRiskId())) {
            Risk existing = riskRepository.findById(node.getRiskId());
            return new StdRiskSyncResult(node.getId(), node.getRiskId(),
                    existing == null ? null : existing.getCode(), false);
        }
        RiskCategory category = firstEnabledCategory();
        Risk risk = new Risk();
        risk.setId(newId());
        risk.setCode(codeGenerator.nextRisk());
        risk.setName(node.getName());
        risk.setCategoryId(category.getId());
        risk.setCategoryName(category.getName());
        risk.setDimension(category.getDimension());
        risk.setDescription(hasText(node.getDescription()) ? node.getDescription() : node.getName());
        risk.setInherentLikelihood(3);
        risk.setInherentImpact(3);
        risk.setInherentScore(9);
        risk.setResidualLikelihood(3);
        risk.setResidualImpact(3);
        risk.setResidualScore(9);
        risk.setRiskLevel("MEDIUM");
        risk.setStrategy("REDUCE");
        risk.setStatus(DRAFT);
        risk.setIsKey(0);
        risk.setOwnerName("内控标准库");
        risk.setSourceType(SYNC_SOURCE_TYPE);
        risk.setReviewCycle("YEARLY");
        LocalDateTime now = LocalDateTime.now();
        risk.setCreatedBy(operator);
        risk.setCreatedAt(now);
        risk.setUpdatedBy(operator);
        risk.setUpdatedAt(now);
        risk.setVersion(1);
        riskRepository.insert(risk);

        node.setRiskId(risk.getId());
        node.setUpdatedBy(operator);
        node.setUpdatedAt(now);
        riskMapRepository.update(node);
        opLogger.log("STD_RISK_MAP", "SYNC", node.getId(), node.getCode(),
                "纳入风险库：" + risk.getCode(), null, operator);
        return new StdRiskSyncResult(node.getId(), risk.getId(), risk.getCode(), true);
    }

    @Transactional
    public Map<String, Object> batchSync(String operator) {
        List<StdRiskMap> unsynced = riskMapRepository.listUnsynced();
        int success = 0;
        List<StdRiskSyncResult> items = new ArrayList<>();
        for (StdRiskMap node : unsynced) {
            StdRiskSyncResult result = syncToRisk(node.getId(), operator);
            items.add(result);
            if (result.isCreated()) {
                success++;
            }
        }
        return Map.of("total", unsynced.size(), "success", success, "skipped", unsynced.size() - success, "items", items);
    }

    private RiskCategory firstEnabledCategory() {
        return categoryRepository.listAll().stream()
                .filter(c -> ACTIVE.equals(c.getStatus()) || "ENABLE".equals(c.getStatus()))
                .findFirst()
                .orElseThrow(() -> new ServiceException("AUD-STD-404 无启用的风险分类，无法纳入风险库", 404));
    }

    private StdRiskMap load(String id) {
        StdRiskMap entity = riskMapRepository.findById(id);
        if (entity == null) {
            throw new ServiceException("AUD-STD-404 风险地图节点不存在", 404);
        }
        return entity;
    }

    private static String requireName(String name) {
        if (!hasText(name)) {
            throw new ServiceException("AUD-STD-400 风险节点名称不能为空", 400);
        }
        return name.trim();
    }

    private static void stamp(StdRiskMap entity, String operator, boolean creating) {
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

    private static void sortTree(List<StdRiskMapNode> nodes, Comparator<StdRiskMapNode> order) {
        nodes.sort(order.thenComparing(n -> n.getCode() == null ? "" : n.getCode()));
        for (StdRiskMapNode node : nodes) {
            if (!node.getChildren().isEmpty()) {
                sortTree(node.getChildren(), order);
            }
        }
    }
}
