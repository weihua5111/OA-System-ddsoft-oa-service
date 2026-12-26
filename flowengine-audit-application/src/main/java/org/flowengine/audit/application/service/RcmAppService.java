package org.flowengine.audit.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.RcmCmd;
import org.flowengine.audit.application.dto.RcmDetail;
import org.flowengine.audit.application.dto.RcmItemCmd;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.entity.RcmItem;
import org.flowengine.audit.domain.model.entity.RcmVersion;
import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.enums.ControlStatus;
import org.flowengine.audit.domain.model.enums.RcmStatus;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RcmQuery;
import org.flowengine.audit.domain.model.stat.RcmCoverage;
import org.flowengine.audit.domain.repository.ControlRepository;
import org.flowengine.audit.domain.repository.RcmRepository;
import org.flowengine.audit.domain.repository.RiskRepository;
import org.flowengine.audit.domain.rule.RcmRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * RCM（风险控制矩阵）应用服务：建矩阵、维护「风险→控制→测试程序」明细、覆盖分析、发布固化版本快照。
 * 已发布的矩阵再次编辑会自动回到 DRAFT（修订中），下次发布版本号 +1，历史版本快照保持不可变。
 */
@Service
@RequiredArgsConstructor
public class RcmAppService {

    private static final Set<String> TEST_METHODS = Set.of(
            "INQUIRY", "OBSERVATION", "INSPECTION", "RE_PERFORMANCE", "WALKTHROUGH", "DATA_ANALYSIS");

    private static final String DRAFT = RcmStatus.DRAFT.getCode();

    private static final String PUBLISHED = RcmStatus.PUBLISHED.getCode();

    private static final String ARCHIVED = RcmStatus.ARCHIVED.getCode();

    private static final String DEFAULT_METHOD = "INSPECTION";

    private final RcmRepository rcmRepository;

    private final RiskRepository riskRepository;

    private final ControlRepository controlRepository;

    private final AuditOpLogger opLogger;

    private final ObjectMapper objectMapper;

    public PageData<Rcm> page(RcmQuery query) {
        return rcmRepository.page(query == null ? new RcmQuery() : query);
    }

    public RcmDetail detail(String id) {
        Rcm rcm = requireRcm(id);
        List<RcmItem> items = rcmRepository.listItems(id);
        RcmCoverage coverage = RcmRule.coverage(id, riskRepository.listBriefs(), items);
        return new RcmDetail(rcm, items, coverage);
    }

    public RcmCoverage coverage(String id) {
        requireRcm(id);
        return RcmRule.coverage(id, riskRepository.listBriefs(), rcmRepository.listItems(id));
    }

    public List<RcmVersion> versions(String id) {
        requireRcm(id);
        return rcmRepository.listVersions(id);
    }

    @Transactional
    public Rcm create(RcmCmd cmd, String operator) {
        if (cmd == null || cmd.rcmYear() == null || cmd.rcmYear() < 2000 || cmd.rcmYear() > 2100) {
            throw new ServiceException("AUD-RCM-400 年度必须在 2000~2100 之间", 400);
        }
        if (!hasText(cmd.name())) {
            throw new ServiceException("AUD-RCM-400 矩阵名称不能为空", 400);
        }
        String orgId = hasText(cmd.orgId()) ? cmd.orgId().trim() : "0";
        String name = cmd.name().trim();
        if (rcmRepository.findDuplicate(cmd.rcmYear(), orgId, name, null) != null) {
            throw new ServiceException("AUD-RCM-409 同年度同组织已存在同名 RCM：" + name, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        Rcm rcm = new Rcm();
        rcm.setId(newId());
        rcm.setOrgId(orgId);
        rcm.setOrgName(cmd.orgName());
        rcm.setRcmYear(cmd.rcmYear());
        rcm.setName(name);
        rcm.setStatus(DRAFT);
        rcm.setVersionNo(0);
        rcm.setItemCount(0);
        rcm.setRiskCount(0);
        rcm.setRemark(cmd.remark());
        rcm.setCreatedBy(operator);
        rcm.setCreatedAt(now);
        rcm.setUpdatedBy(operator);
        rcm.setUpdatedAt(now);
        rcm.setVersion(1);
        rcmRepository.insert(rcm);
        opLogger.log("RCM", "CREATE", rcm.getId(), name, "新建控制矩阵：" + rcm.getRcmYear() + " " + name, null, operator);
        return rcm;
    }

    @Transactional
    public RcmItem saveItem(RcmItemCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.rcmId())) {
            throw new ServiceException("AUD-RCM-400 矩阵 ID 不能为空", 400);
        }
        Rcm rcm = requireRcm(cmd.rcmId());
        assertEditable(rcm);
        if (!hasText(cmd.riskId())) {
            throw new ServiceException("AUD-RCM-400 风险不能为空", 400);
        }
        if (!hasText(cmd.controlId())) {
            throw new ServiceException("AUD-RCM-400 控制不能为空", 400);
        }
        if (!hasText(cmd.testProcedure())) {
            throw new ServiceException("AUD-RCM-422 测试程序不能为空", 422);
        }
        String method = hasText(cmd.testMethod()) ? cmd.testMethod().trim() : DEFAULT_METHOD;
        if (!TEST_METHODS.contains(method)) {
            throw new ServiceException("AUD-RCM-400 测试方法仅支持 INQUIRY/OBSERVATION/INSPECTION/RE_PERFORMANCE/WALKTHROUGH/DATA_ANALYSIS", 400);
        }
        Risk risk = riskRepository.findById(cmd.riskId());
        if (risk == null) {
            throw new ServiceException("AUD-RCM-404 风险不存在", 404);
        }
        Control control = controlRepository.findById(cmd.controlId());
        if (control == null) {
            throw new ServiceException("AUD-RCM-404 控制不存在", 404);
        }
        if (ControlStatus.INVALID.getCode().equals(control.getStatus())) {
            throw new ServiceException("AUD-RCM-422 已失效的控制不能纳入控制矩阵", 422);
        }
        String existingId = hasText(cmd.id()) ? cmd.id().trim() : null;
        if (rcmRepository.findDuplicateItem(rcm.getId(), risk.getId(), control.getId(), existingId) != null) {
            throw new ServiceException("AUD-RCM-409 该风险已映射相同控制，不能重复添加", 409);
        }
        LocalDateTime now = LocalDateTime.now();
        RcmItem item;
        boolean creating = existingId == null;
        if (creating) {
            item = new RcmItem();
            item.setId(newId());
            item.setRcmId(rcm.getId());
            item.setOrgId(rcm.getOrgId());
            item.setCreatedBy(operator);
            item.setCreatedAt(now);
            item.setVersion(1);
        } else {
            item = rcmRepository.findItemById(existingId);
            if (item == null || !rcm.getId().equals(item.getRcmId())) {
                throw new ServiceException("AUD-RCM-404 明细行不存在", 404);
            }
        }
        item.setRiskId(risk.getId());
        item.setRiskCode(risk.getCode());
        item.setRiskName(risk.getName());
        item.setControlId(control.getId());
        item.setControlCode(control.getCode());
        item.setControlName(control.getName());
        item.setControlObjective(control.getObjective());
        item.setControlActivity(control.getDescription());
        item.setFrequency(control.getFrequency());
        item.setKeyControl(control.getIsKey() == null ? 0 : control.getIsKey());
        item.setSystemName(control.getSystemName());
        item.setTestProcedure(cmd.testProcedure().trim());
        item.setTestMethod(method);
        item.setOwnerDept(cmd.ownerDept());
        item.setOwnerPost(cmd.ownerPost());
        item.setWalkthroughRequired(cmd.walkthroughRequired() != null && cmd.walkthroughRequired() == 1 ? 1 : 0);
        if (cmd.sort() != null) {
            item.setSort(cmd.sort());
        } else if (creating) {
            item.setSort((int) rcmRepository.countItems(rcm.getId()) + 1);
        }
        item.setUpdatedBy(operator);
        item.setUpdatedAt(now);
        if (creating) {
            rcmRepository.insertItem(item);
        } else {
            rcmRepository.updateItem(item);
        }
        revertPublishedToDraft(rcm, operator);
        refreshCounters(rcm);
        opLogger.log("RCM", creating ? "ITEM_CREATE" : "ITEM_UPDATE", item.getId(), item.getRiskCode(),
                (creating ? "新增" : "修改") + " RCM 明细：" + risk.getCode() + " → " + control.getCode(), null, operator);
        return item;
    }

    @Transactional
    public void removeItem(String itemId, String operator) {
        RcmItem item = rcmRepository.findItemById(itemId);
        if (item == null) {
            throw new ServiceException("AUD-RCM-404 明细行不存在", 404);
        }
        Rcm rcm = requireRcm(item.getRcmId());
        assertEditable(rcm);
        rcmRepository.softDeleteItem(itemId);
        revertPublishedToDraft(rcm, operator);
        refreshCounters(rcm);
        opLogger.log("RCM", "ITEM_DELETE", itemId, item.getRiskCode(), "移除 RCM 明细：" + item.getRiskCode(), null, operator);
    }

    @Transactional
    public Rcm publish(String id, String operator) {
        Rcm rcm = requireRcm(id);
        List<RcmItem> items = rcmRepository.listItems(id);
        RcmRule.assertPublishable(rcm, items);
        LocalDateTime now = LocalDateTime.now();
        int nextVersion = (rcm.getVersionNo() == null ? 0 : rcm.getVersionNo()) + 1;
        rcm.setVersionNo(nextVersion);
        rcm.setStatus(PUBLISHED);
        rcm.setPublishedAt(now);
        rcm.setPublishedBy(operator);
        rcm.setItemCount(items.size());
        rcm.setRiskCount((int) items.stream().map(RcmItem::getRiskId).distinct().count());
        rcm.setUpdatedBy(operator);
        rcm.setUpdatedAt(now);
        rcmRepository.update(rcm);

        RcmVersion version = new RcmVersion();
        version.setId(newId());
        version.setRcmId(id);
        version.setVersionNo(nextVersion);
        version.setItemCount(items.size());
        version.setSnapshotJson(snapshot(rcm, items, now));
        version.setPublishedBy(operator);
        version.setPublishedAt(now);
        version.setCreatedBy(operator);
        version.setCreatedAt(now);
        version.setUpdatedBy(operator);
        version.setUpdatedAt(now);
        version.setVersion(1);
        rcmRepository.insertVersion(version);
        opLogger.log("RCM", "PUBLISH", id, rcm.getName(),
                "发布控制矩阵 V" + nextVersion + "（" + items.size() + " 条明细）", null, operator);
        return rcm;
    }

    @Transactional
    public void archive(String id, String operator) {
        Rcm rcm = requireRcm(id);
        if (!PUBLISHED.equals(rcm.getStatus())) {
            throw new ServiceException("AUD-RCM-409 仅已发布的 RCM 可归档", 409);
        }
        rcm.setStatus(ARCHIVED);
        rcm.setUpdatedBy(operator);
        rcm.setUpdatedAt(LocalDateTime.now());
        rcmRepository.update(rcm);
        opLogger.log("RCM", "ARCHIVE", id, rcm.getName(), "归档控制矩阵：" + rcm.getName(), null, operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        Rcm rcm = requireRcm(id);
        if (!DRAFT.equals(rcm.getStatus()) || (rcm.getVersionNo() != null && rcm.getVersionNo() > 0)) {
            throw new ServiceException("AUD-RCM-409 仅未发布过的草稿矩阵可删除，已发布版本请归档", 409);
        }
        rcmRepository.deleteItemsByRcm(id);
        rcmRepository.softDelete(id);
        opLogger.log("RCM", "DELETE", id, rcm.getName(), "删除控制矩阵：" + rcm.getName(), null, operator);
    }

    private Rcm requireRcm(String id) {
        Rcm rcm = rcmRepository.findById(id);
        if (rcm == null) {
            throw new ServiceException("AUD-RCM-404 控制矩阵不存在", 404);
        }
        return rcm;
    }

    private void assertEditable(Rcm rcm) {
        if (ARCHIVED.equals(rcm.getStatus())) {
            throw new ServiceException("AUD-RCM-409 已归档的 RCM 不可编辑", 409);
        }
    }

    private void revertPublishedToDraft(Rcm rcm, String operator) {
        if (PUBLISHED.equals(rcm.getStatus())) {
            rcm.setStatus(DRAFT);
            rcm.setUpdatedBy(operator);
            String summary = "已发布矩阵发生修订，状态回到编制中（当前已发布版本 V" + rcm.getVersionNo() + "）";
            opLogger.log("RCM", "REVISE", rcm.getId(), rcm.getName(), summary, null, operator);
        }
    }

    private void refreshCounters(Rcm rcm) {
        rcm.setItemCount((int) rcmRepository.countItems(rcm.getId()));
        rcm.setRiskCount((int) rcmRepository.countDistinctRisks(rcm.getId()));
        rcm.setUpdatedAt(LocalDateTime.now());
        rcmRepository.update(rcm);
    }

    private String snapshot(Rcm rcm, List<RcmItem> items, LocalDateTime now) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("rcmId", rcm.getId());
        root.put("name", rcm.getName());
        root.put("rcmYear", rcm.getRcmYear());
        root.put("orgName", rcm.getOrgName());
        root.put("versionNo", rcm.getVersionNo());
        root.put("publishedAt", now.toString());
        root.put("publishedBy", rcm.getPublishedBy());
        root.put("items", items);
        try {
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new ServiceException("AUD-RCM-500 版本快照序列化失败", 500);
        }
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}