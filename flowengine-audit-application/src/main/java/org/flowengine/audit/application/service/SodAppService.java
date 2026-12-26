package org.flowengine.audit.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ConflictDetail;
import org.flowengine.audit.application.dto.ConflictHandleCmd;
import org.flowengine.audit.application.dto.ConflictWaiveCmd;
import org.flowengine.audit.application.dto.PairCmd;
import org.flowengine.audit.application.dto.ScanResult;
import org.flowengine.audit.application.dto.SodRuleCmd;
import org.flowengine.audit.application.dto.SodRuleDetail;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.SodConflict;
import org.flowengine.audit.domain.model.entity.SodDemoGrant;
import org.flowengine.audit.domain.model.entity.SodRolePair;
import org.flowengine.audit.domain.model.entity.SodRule;
import org.flowengine.audit.domain.model.entity.SodScanLog;
import org.flowengine.audit.domain.model.enums.SodConflictStatus;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.SodConflictQuery;
import org.flowengine.audit.domain.model.query.SodRuleQuery;
import org.flowengine.audit.domain.model.query.SodScanLogQuery;
import org.flowengine.audit.domain.repository.SodRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 职责分离（SoD）应用服务：规则维护、自动扫描复现冲突、人工复核、豁免审批、整改清单导出。
 */
@Service
@RequiredArgsConstructor
public class SodAppService {

    private final SodRepository sodRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    private final ObjectMapper objectMapper;

    public PageData<SodRule> rulePage(SodRuleQuery query) {
        return sodRepository.rulePage(query == null ? new SodRuleQuery() : query);
    }

    public SodRuleDetail ruleDetail(String id) {
        SodRule rule = requireRule(id);
        List<SodRolePair> pairs = sodRepository.listPairs(id);
        return new SodRuleDetail(rule, pairs);
    }

    @Transactional
    public SodRule createRule(SodRuleCmd cmd, String operator) {
        String name = requireName(cmd.name());
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextSodRule();
        if (sodRepository.findRuleByCode(code) != null) {
            throw new ServiceException("AUD-SOD-409 规则编码已存在：" + code, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        SodRule rule = new SodRule();
        rule.setId(newId());
        rule.setCode(code);
        rule.setName(name);
        rule.setRuleType(hasText(cmd.ruleType()) ? cmd.ruleType().trim() : "ROLE_GROUP");
        rule.setDescription(cmd.description());
        rule.setRiskLevel(hasText(cmd.riskLevel()) ? cmd.riskLevel().trim() : "MEDIUM");
        rule.setAllowWaive(cmd.allowWaive() == null ? 0 : cmd.allowWaive());
        rule.setStatus(hasText(cmd.status()) ? cmd.status().trim() : "ENABLE");
        rule.setCreatedBy(operator);
        rule.setCreatedAt(now);
        rule.setUpdatedBy(operator);
        rule.setUpdatedAt(now);
        rule.setVersion(1);
        sodRepository.insertRule(rule);
        replacePairs(rule.getId(), cmd.pairs());
        opLogger.log("SOD", "RULE_CREATE", rule.getId(), code, "新增 SoD 规则：" + name, null, operator);
        return rule;
    }

    @Transactional
    public void updateRule(String id, SodRuleCmd cmd, String operator) {
        SodRule rule = requireRule(id);
        rule.setName(requireName(cmd.name()));
        if (hasText(cmd.ruleType())) {
            rule.setRuleType(cmd.ruleType().trim());
        }
        rule.setDescription(cmd.description());
        if (hasText(cmd.riskLevel())) {
            rule.setRiskLevel(cmd.riskLevel().trim());
        }
        if (cmd.allowWaive() != null) {
            rule.setAllowWaive(cmd.allowWaive());
        }
        if (hasText(cmd.status())) {
            rule.setStatus(cmd.status().trim());
        }
        rule.setUpdatedBy(operator);
        rule.setUpdatedAt(LocalDateTime.now());
        sodRepository.updateRule(rule);
        replacePairs(rule.getId(), cmd.pairs());
        opLogger.log("SOD", "RULE_UPDATE", id, rule.getCode(), "修改 SoD 规则：" + rule.getName(), null, operator);
    }

    @Transactional
    public void deleteRule(String id, String operator) {
        SodRule rule = requireRule(id);
        sodRepository.softDeleteRule(id);
        opLogger.log("SOD", "RULE_DELETE", id, rule.getCode(), "删除 SoD 规则：" + rule.getName(), null, operator);
    }

    public PageData<SodConflict> conflictPage(SodConflictQuery query) {
        return sodRepository.conflictPage(query == null ? new SodConflictQuery() : query);
    }

    public ConflictDetail conflictDetail(String id) {
        SodConflict conflict = requireConflict(id);
        SodRule rule = sodRepository.findRuleById(conflict.getRuleId());
        return new ConflictDetail(conflict, rule);
    }

    @Transactional
    public void handleConflict(String id, ConflictHandleCmd cmd, String operator) {
        SodConflict conflict = requireConflict(id);
        if (!org.flowengine.audit.domain.rule.SodRule.canHandle(conflict.getStatus())) {
            throw new ServiceException("AUD-SOD-409 仅待处理或已忽略的冲突可人工复核处理", 409);
        }
        if (cmd == null || !hasText(cmd.handleMeasure())) {
            throw new ServiceException("AUD-SOD-400 处理措施不能为空", 400);
        }
        conflict.setHandleMeasure(cmd.handleMeasure().trim());
        conflict.setHandler(hasText(cmd.handler()) ? cmd.handler().trim() : operator);
        conflict.setHandledAt(LocalDateTime.now());
        conflict.setStatus(SodConflictStatus.RESOLVED.getCode());
        conflict.setUpdatedBy(operator);
        conflict.setUpdatedAt(LocalDateTime.now());
        sodRepository.updateConflict(conflict);
        opLogger.log("SOD", "CONFLICT_HANDLE", id, conflict.getRuleCode(),
                "处理 SoD 冲突：" + conflict.getUserName() + " " + conflict.getRoleA() + " / " + conflict.getRoleB(),
                null, operator);
    }

    @Transactional
    public void waiveConflict(String id, ConflictWaiveCmd cmd, String operator) {
        SodConflict conflict = requireConflict(id);
        SodRule rule = sodRepository.findRuleById(conflict.getRuleId());
        boolean allowWaive = rule != null && rule.getAllowWaive() != null && rule.getAllowWaive() == 1;
        if (cmd == null) {
            throw new ServiceException("AUD-SOD-400 豁免入参不能为空", 400);
        }
        org.flowengine.audit.domain.rule.SodRule.assertWaive(allowWaive, cmd.waiveDeadline(), cmd.waiveApprover(), LocalDate.now());
        conflict.setWaiveReason(cmd.waiveReason());
        conflict.setWaiveApprover(cmd.waiveApprover().trim());
        conflict.setWaiveDeadline(cmd.waiveDeadline());
        conflict.setWaivedAt(LocalDateTime.now());
        conflict.setStatus(SodConflictStatus.WAIVED.getCode());
        conflict.setUpdatedBy(operator);
        conflict.setUpdatedAt(LocalDateTime.now());
        sodRepository.updateConflict(conflict);
        opLogger.log("SOD", "CONFLICT_WAIVE", id, conflict.getRuleCode(),
                "豁免 SoD 冲突：" + conflict.getUserName() + "，期限至 " + cmd.waiveDeadline(), null, operator);
    }

    /**
     * 自动扫描：基于启用规则与演示授权名册复现冲突；已存在且未忽略的同用户同规则同对冲突不重复生成。
     * 返回冲突总数与本次新增数，并写入扫描日志。
     */
    @Transactional
    public ScanResult scan(String operator) {
        LocalDateTime startedAt = LocalDateTime.now();
        List<SodDemoGrant> grants = sodRepository.listDemoGrants();
        Map<String, Holder> holders = new HashMap<>();
        Set<String> roleNames = new LinkedHashSet<>();
        for (SodDemoGrant grant : grants) {
            Holder holder = holders.computeIfAbsent(grant.getUserId(), k -> new Holder(grant.getUserName()));
            if (hasText(grant.getRoleName())) {
                holder.roles.add(grant.getRoleName().trim());
                roleNames.add(grant.getRoleName().trim());
            }
            if (hasText(grant.getPrivilegeName())) {
                holder.privs.add(grant.getPrivilegeName().trim());
            }
        }

        List<SodRule> rules = sodRepository.rulePage(new SodRuleQuery()).getRows().stream()
                .filter(r -> "ENABLE".equals(r.getStatus())).toList();
        List<SodRolePair> pairs = sodRepository.listAllPairs();

        List<SodConflict> existing = sodRepository.conflictPage(new SodConflictQuery()).getRows();
        Set<String> existingKeys = new LinkedHashSet<>();
        for (SodConflict conflict : existing) {
            if (!SodConflictStatus.IGNORED.getCode().equals(conflict.getStatus())) {
                existingKeys.add(conflictKey(conflict.getUserId(), conflict.getRuleId(), conflict.getRoleA(), conflict.getRoleB()));
            }
        }

        int newCount = 0;
        List<SodConflict> detected = new ArrayList<>();
        for (SodRule rule : rules) {
            List<SodRolePair> rulePairs = pairs.stream().filter(p -> p.getRuleId().equals(rule.getId())).toList();
            for (SodRolePair pair : rulePairs) {
                boolean byPriv = "PRIV".equals(pair.getPairType());
                for (Map.Entry<String, Holder> entry : holders.entrySet()) {
                    Holder holder = entry.getValue();
                    boolean both = byPriv
                            ? org.flowengine.audit.domain.rule.SodRule.holdsBothSides(holder.privs, pair.getPrivA(), pair.getPrivB())
                            : org.flowengine.audit.domain.rule.SodRule.holdsBothSides(holder.roles, pair.getRoleA(), pair.getRoleB());
                    if (!both) {
                        continue;
                    }
                    String key = conflictKey(entry.getKey(), rule.getId(), pair.getRoleA(), pair.getRoleB());
                    if (existingKeys.contains(key)) {
                        continue;
                    }
                    SodConflict conflict = buildConflict(rule, pair, entry.getKey(), holder, byPriv, operator);
                    sodRepository.insertConflict(conflict);
                    existingKeys.add(key);
                    detected.add(conflict);
                    newCount++;
                }
            }
        }

        LocalDateTime finishedAt = LocalDateTime.now();
        SodScanLog log = new SodScanLog();
        log.setId(newId());
        log.setScanType("MANUAL");
        log.setTotalGrants(grants.size());
        log.setScannedRoles(roleNames.size());
        log.setConflictCount(existing.size() + newCount);
        log.setNewConflictCount(newCount);
        log.setStatus("SUCCESS");
        log.setOperator(operator);
        log.setRemark("岗位/权限 SoD 扫描完成，识别冲突 " + (existing.size() + newCount) + " 项，本次新增 " + newCount + " 项。");
        log.setSnapshotJson(writeSnapshot(rules.size(), pairs.size(), grants.size(), existing.size() + newCount, newCount));
        log.setStartedAt(startedAt);
        log.setFinishedAt(finishedAt);
        log.setCreatedBy(operator);
        log.setCreatedAt(finishedAt);
        log.setUpdatedBy(operator);
        log.setUpdatedAt(finishedAt);
        log.setVersion(1);
        sodRepository.insertScanLog(log);
        opLogger.log("SOD", "SCAN", log.getId(), null, "SoD 扫描完成：冲突 " + log.getConflictCount() + " 项，新增 " + newCount + " 项", null, operator);
        return new ScanResult(log.getConflictCount(), newCount, log);
    }

    public PageData<SodScanLog> scanLogPage(SodScanLogQuery query) {
        return sodRepository.scanLogPage(query == null ? new SodScanLogQuery() : query);
    }

    /** 导出整改清单（JSON 视图返回；CSV 文本由 toCsv 生成）。 */
    public List<SodConflict> exportConflicts(SodConflictQuery query) {
        return sodRepository.conflictPage(query == null ? new SodConflictQuery() : query).getRows();
    }

    public String toCsv(List<SodConflict> conflicts) {
        StringBuilder sb = new StringBuilder();
        sb.append("冲突编号,规则,用户,岗位/权限A,岗位/权限B,风险等级,状态,处理措施,豁免审批人,豁免期限\n");
        for (SodConflict c : conflicts) {
            sb.append(c.getId()).append(',')
                    .append(c.getRuleCode()).append(',')
                    .append(c.getUserName()).append(',')
                    .append(c.getRoleA()).append(',')
                    .append(c.getRoleB()).append(',')
                    .append(c.getRiskLevel()).append(',')
                    .append(c.getStatus()).append(',')
                    .append(escape(c.getHandleMeasure())).append(',')
                    .append(escape(c.getWaiveApprover())).append(',')
                    .append(c.getWaiveDeadline() == null ? "" : c.getWaiveDeadline()).append('\n');
        }
        return sb.toString();
    }

    private SodConflict buildConflict(SodRule rule, SodRolePair pair, String userId, Holder holder,
                                      boolean byPriv, String operator) {
        SodConflict conflict = new SodConflict();
        conflict.setId(newId());
        conflict.setRuleId(rule.getId());
        conflict.setRuleCode(rule.getCode());
        conflict.setRuleName(rule.getName());
        conflict.setUserId(userId);
        conflict.setUserName(holder.name);
        conflict.setRoleA(byPriv ? pair.getPrivA() : pair.getRoleA());
        conflict.setRoleB(byPriv ? pair.getPrivB() : pair.getRoleB());
        conflict.setConflictDesc("同一人同时持有「" + conflict.getRoleA() + "」与「" + conflict.getRoleB()
                + "」" + (byPriv ? "权限" : "岗位") + "，违反 " + rule.getCode() + " 职责分离要求。");
        conflict.setRiskLevel(rule.getRiskLevel());
        conflict.setStatus(SodConflictStatus.OPEN.getCode());
        conflict.setSource("SCAN");
        conflict.setCreatedBy(operator);
        conflict.setCreatedAt(LocalDateTime.now());
        conflict.setUpdatedBy(operator);
        conflict.setUpdatedAt(LocalDateTime.now());
        conflict.setVersion(1);
        return conflict;
    }

    private void replacePairs(String ruleId, List<PairCmd> pairs) {
        List<SodRolePair> entities = new ArrayList<>();
        if (pairs != null) {
            int sort = 1;
            for (PairCmd pair : pairs) {
                SodRolePair entity = new SodRolePair();
                entity.setId(hasText(pair.id()) ? pair.id().trim() : newId());
                entity.setRuleId(ruleId);
                entity.setPairType(hasText(pair.pairType()) ? pair.pairType().trim() : "ROLE");
                entity.setRoleA(pair.roleA());
                entity.setRoleB(pair.roleB());
                entity.setPrivA(pair.privA());
                entity.setPrivB(pair.privB());
                entity.setDescription(pair.description());
                entity.setSort(pair.sort() == null ? sort : pair.sort());
                entities.add(entity);
                sort++;
            }
        }
        sodRepository.replacePairs(ruleId, entities);
    }

    private static String conflictKey(String userId, String ruleId, String sideA, String sideB) {
        return userId + "|" + ruleId + "|" + sideA + "|" + sideB;
    }

    private SodRule requireRule(String id) {
        SodRule rule = sodRepository.findRuleById(id);
        if (rule == null) {
            throw new ServiceException("AUD-SOD-404 规则不存在", 404);
        }
        return rule;
    }

    private SodConflict requireConflict(String id) {
        SodConflict conflict = sodRepository.findConflictById(id);
        if (conflict == null) {
            throw new ServiceException("AUD-SOD-404 冲突记录不存在", 404);
        }
        return conflict;
    }

    private static String requireName(String name) {
        if (!hasText(name)) {
            throw new ServiceException("AUD-SOD-400 规则名称不能为空", 400);
        }
        return name.trim();
    }

    private String writeSnapshot(int rules, int pairs, int grants, int conflicts, int newConflicts) {
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("rules", rules);
        snapshot.put("pairs", pairs);
        snapshot.put("grants", grants);
        snapshot.put("conflicts", conflicts);
        snapshot.put("new", newConflicts);
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace(",", "，").replace("\n", " ");
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /** 演示授权名册在内存中的聚合持有人。 */
    private static final class Holder {

        private final String name;

        private final Set<String> roles = new LinkedHashSet<>();

        private final Set<String> privs = new LinkedHashSet<>();

        private Holder(String name) {
            this.name = name;
        }
    }
}
