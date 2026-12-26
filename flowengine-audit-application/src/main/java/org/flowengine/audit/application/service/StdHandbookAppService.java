package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.StdHandbookCmd;
import org.flowengine.audit.application.dto.StdHandbookItemCmd;
import org.flowengine.audit.application.dto.StdHandbookItemDetail;
import org.flowengine.audit.application.dto.StdHandbookItemRelCmd;
import org.flowengine.audit.application.dto.StdPublishResult;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.StdBizDomain;
import org.flowengine.audit.domain.model.entity.StdHandbook;
import org.flowengine.audit.domain.model.entity.StdHandbookItem;
import org.flowengine.audit.domain.model.entity.StdHandbookItemRel;
import org.flowengine.audit.domain.model.enums.StdHandbookStatus;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.StdHandbookItemQuery;
import org.flowengine.audit.domain.model.query.StdHandbookQuery;
import org.flowengine.audit.domain.repository.StdBizDomainRepository;
import org.flowengine.audit.domain.repository.StdHandbookItemRepository;
import org.flowengine.audit.domain.repository.StdHandbookRepository;
import org.flowengine.audit.domain.rule.HandbookPublishRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * 内控手册版本 + 条目库应用服务：条目分页 / 详情 / 增改 / 状态 / 删除保护 / 发布快照 / 版本克隆。
 */
@Service
@RequiredArgsConstructor
public class StdHandbookAppService {

    private static final int MISSING_PREVIEW_LIMIT = 50;

    private final StdHandbookRepository handbookRepository;

    private final StdHandbookItemRepository itemRepository;

    private final StdBizDomainRepository bizDomainRepository;

    private final AuditOpLogger opLogger;

    public PageData<StdHandbook> page(StdHandbookQuery query) {
        return handbookRepository.page(query == null ? new StdHandbookQuery() : query);
    }

    public PageData<StdHandbookItem> itemPage(StdHandbookItemQuery query) {
        List<String> bizNodeIds = resolveBizNodeIds(query);
        return itemRepository.page(query == null ? new StdHandbookItemQuery() : query, bizNodeIds);
    }

    public StdHandbookItemDetail itemDetail(String id) {
        StdHandbookItem item = loadItem(id);
        StdHandbookItemDetail detail = new StdHandbookItemDetail();
        copyItem(detail, item);
        detail.setRels(itemRepository.listRels(id));
        return detail;
    }

    @Transactional
    public String itemCreate(StdHandbookItemCmd cmd, String operator) {
        StdHandbook handbook = loadHandbook(cmd.handbookId());
        if (HandbookPublishRule.isPublished(handbook.getStatus())) {
            throw new ServiceException("AUD-STD-409 已发布的手册不可新增条目，请先创建下一版草稿", 409);
        }
        StdBizDomain bizNode = resolveBizNode(cmd.bizNodeId());
        StdHandbookItem item = new StdHandbookItem();
        item.setId(newId());
        item.setHandbookId(handbook.getId());
        fillFromCmd(item, cmd, bizNode);
        item.setSourceType("STD_HANDBOOK");
        item.setStatus(StdHandbookStatus.DRAFT.getCode());
        item.setKeyControlFlag(cmd.keyControlFlag() == null ? 0 : cmd.keyControlFlag());
        item.setSnapshotHash(sha256(canonicalText(item)));
        item.setSort(0);
        stamp(item, operator, true);
        itemRepository.insert(item);
        itemRepository.replaceRels(item.getId(), toRelEntities(item.getId(), cmd.rels()));
        opLogger.log("STD_HANDBOOK_ITEM", "CREATE", item.getId(), item.getSerialNo(),
                "新增手册条目：" + item.getBizItemName(), null, operator);
        return item.getId();
    }

    @Transactional
    public void itemUpdate(String id, StdHandbookItemCmd cmd, String operator) {
        StdHandbookItem item = loadItem(id);
        HandbookPublishRule.assertEditable(item.getStatus());
        StdBizDomain bizNode = resolveBizNode(cmd.bizNodeId());
        fillFromCmd(item, cmd, bizNode);
        item.setSnapshotHash(sha256(canonicalText(item)));
        stamp(item, operator, false);
        itemRepository.update(item);
        itemRepository.replaceRels(item.getId(), toRelEntities(item.getId(), cmd.rels()));
        opLogger.log("STD_HANDBOOK_ITEM", "UPDATE", id, item.getSerialNo(),
                "修改手册条目：" + item.getBizItemName(), null, operator);
    }

    @Transactional
    public void itemStatus(String id, String status, String operator) {
        if (StdHandbookStatus.fromCode(status) == null) {
            throw new ServiceException("AUD-STD-400 条目状态取值非法", 400);
        }
        if (StdHandbookStatus.PUBLISHED.getCode().equals(status)) {
            throw new ServiceException("AUD-STD-409 条目发布请走手册发布流程", 409);
        }
        StdHandbookItem item = loadItem(id);
        HandbookPublishRule.assertEditable(item.getStatus());
        item.setStatus(status);
        stamp(item, operator, false);
        itemRepository.update(item);
        opLogger.log("STD_HANDBOOK_ITEM", "STATUS", id, item.getSerialNo(),
                "条目状态变更为 " + status, null, operator);
    }

    @Transactional
    public void itemDelete(String id, String operator) {
        StdHandbookItem item = loadItem(id);
        if (itemRepository.hasRel(id)) {
            throw new ServiceException("AUD-STD-409 条目已被制度 / 控制 / 合规义务 / 风险引用，不可删除，仅可废止", 409);
        }
        itemRepository.softDelete(id);
        opLogger.log("STD_HANDBOOK_ITEM", "DELETE", id, item.getSerialNo(),
                "删除手册条目：" + item.getBizItemName(), null, operator);
    }

    @Transactional
    public StdPublishResult publish(String handbookId, String operator) {
        StdHandbook handbook = loadHandbook(handbookId);
        List<StdHandbookItem> items = itemRepository.listByHandbook(handbookId);
        StdPublishResult result = new StdPublishResult();
        result.setHandbookId(handbookId);
        result.setTotalItems(items.size());

        List<StdPublishResult.MissingItem> missing = new ArrayList<>();
        for (StdHandbookItem item : items) {
            List<String> reasons = HandbookPublishRule.missingReasons(item);
            if (!reasons.isEmpty()) {
                if (missing.size() < MISSING_PREVIEW_LIMIT) {
                    missing.add(new StdPublishResult.MissingItem(item.getSerialNo(), item.getBizItemName(), reasons));
                }
            }
        }
        result.setMissingCount(missing.size());
        result.setMissing(missing);
        if (!missing.isEmpty()) {
            result.setPublished(false);
            opLogger.log("STD_HANDBOOK", "PUBLISH_CHECK", handbookId, handbook.getTitle(),
                    "发布校验未通过：缺失条目 " + missing.size() + " 条", null, operator);
            return result;
        }

        LocalDateTime now = LocalDateTime.now();
        for (StdHandbookItem item : items) {
            item.setStatus(StdHandbookStatus.PUBLISHED.getCode());
            item.setSnapshotHash(sha256(canonicalText(item)));
            item.setUpdatedBy(operator);
            item.setUpdatedAt(now);
            itemRepository.update(item);
        }
        handbook.setStatus(StdHandbookStatus.PUBLISHED.getCode());
        handbook.setPublishedAt(now);
        handbook.setSnapshotHash(sha256("HANDBOOK:" + handbookId + ":" + items.size()));
        handbook.setUpdatedBy(operator);
        handbook.setUpdatedAt(now);
        handbookRepository.update(handbook);
        result.setPublished(true);
        result.setSnapshotHash(handbook.getSnapshotHash());
        opLogger.log("STD_HANDBOOK", "PUBLISH", handbookId, handbook.getTitle(),
                "手册发布成功，条目 " + items.size() + " 条", null, operator);
        return result;
    }

    public List<StdHandbook> versions() {
        return handbookRepository.listVersions();
    }

    @Transactional
    public String clone(String handbookId, String operator) {
        StdHandbook source = loadHandbook(handbookId);
        int nextVersionNo = handbookRepository.listVersions().stream()
                .filter(h -> source.getYear().equals(h.getYear()))
                .map(StdHandbook::getVersionNo)
                .max(Integer::compare)
                .orElse(source.getVersionNo()) + 1;
        StdHandbook draft = new StdHandbook();
        draft.setId(newId());
        draft.setYear(source.getYear());
        draft.setVersionNo(nextVersionNo);
        draft.setTitle(source.getTitle() + "（下一版草稿）");
        draft.setStatus(StdHandbookStatus.DRAFT.getCode());
        draft.setRemark(source.getRemark());
        stamp(draft, operator, true);
        handbookRepository.insert(draft);

        List<StdHandbookItem> sourceItems = itemRepository.listByHandbook(handbookId);
        for (StdHandbookItem src : sourceItems) {
            StdHandbookItem copy = new StdHandbookItem();
            copy.setId(newId());
            copy.setHandbookId(draft.getId());
            copy.setSerialNo(src.getSerialNo());
            copy.setBizNodeId(src.getBizNodeId());
            copy.setBizNodeName(src.getBizNodeName());
            copy.setBizPath(src.getBizPath());
            copy.setLevel1Biz(src.getLevel1Biz());
            copy.setLevel2Biz(src.getLevel2Biz());
            copy.setBizItemName(src.getBizItemName());
            copy.setPolicyRuleText(src.getPolicyRuleText());
            copy.setIcGuidelineText(src.getIcGuidelineText());
            copy.setComplianceText(src.getComplianceText());
            copy.setRiskCategoryText(src.getRiskCategoryText());
            copy.setHiddenPartText(src.getHiddenPartText());
            copy.setRequirementText(src.getRequirementText());
            copy.setKeyControlFlag(src.getKeyControlFlag());
            copy.setSourceType(src.getSourceType());
            copy.setStatus(StdHandbookStatus.DRAFT.getCode());
            copy.setSnapshotHash(src.getSnapshotHash());
            copy.setSort(src.getSort());
            stamp(copy, operator, true);
            itemRepository.insert(copy);
            itemRepository.replaceRels(copy.getId(), copyRels(src.getId(), copy.getId()));
        }
        opLogger.log("STD_HANDBOOK", "CLONE", draft.getId(), draft.getTitle(),
                "克隆下一版草稿，条目 " + sourceItems.size() + " 条", null, operator);
        return draft.getId();
    }

    public String createHandbook(StdHandbookCmd cmd, String operator) {
        StdHandbook handbook = new StdHandbook();
        handbook.setId(newId());
        handbook.setYear(cmd.year());
        handbook.setVersionNo(cmd.versionNo() == null ? 1 : cmd.versionNo());
        handbook.setTitle(requireText(cmd.title(), "手册标题"));
        handbook.setStatus(StdHandbookStatus.DRAFT.getCode());
        handbook.setRemark(cmd.remark());
        stamp(handbook, operator, true);
        handbookRepository.insert(handbook);
        opLogger.log("STD_HANDBOOK", "CREATE", handbook.getId(), handbook.getTitle(), "新增内控手册版本", null, operator);
        return handbook.getId();
    }

    private List<String> resolveBizNodeIds(StdHandbookItemQuery query) {
        if (query == null || !hasText(query.getBizNodeId())) {
            return null;
        }
        StdBizDomain node = bizDomainRepository.findById(query.getBizNodeId());
        if (node == null) {
            return List.of("__NOT_FOUND__");
        }
        if (!query.isIncludeChildren()) {
            return List.of(node.getId());
        }
        List<String> ids = new ArrayList<>();
        ids.add(node.getId());
        for (StdBizDomain child : bizDomainRepository.listDescendants(node.getPath() + "/")) {
            ids.add(child.getId());
        }
        return ids;
    }

    private StdBizDomain resolveBizNode(String bizNodeId) {
        if (!hasText(bizNodeId)) {
            return null;
        }
        StdBizDomain node = bizDomainRepository.findById(bizNodeId);
        if (node == null) {
            throw new ServiceException("AUD-STD-404 业务领域节点不存在", 404);
        }
        return node;
    }

    private void fillFromCmd(StdHandbookItem item, StdHandbookItemCmd cmd, StdBizDomain bizNode) {
        item.setBizNodeId(bizNode == null ? cmd.bizNodeId() : bizNode.getId());
        item.setBizNodeName(bizNode == null ? null : bizNode.getName());
        item.setBizPath(bizNode == null ? null : bizNode.getPath());
        item.setLevel1Biz(emptyToNull(cmd.level1Biz()));
        item.setLevel2Biz(emptyToNull(cmd.level2Biz()));
        item.setBizItemName(requireText(cmd.bizItemName(), "业务事项名称"));
        item.setPolicyRuleText(emptyToNull(cmd.policyRuleText()));
        item.setIcGuidelineText(emptyToNull(cmd.icGuidelineText()));
        item.setComplianceText(emptyToNull(cmd.complianceText()));
        item.setRiskCategoryText(emptyToNull(cmd.riskCategoryText()));
        item.setHiddenPartText(emptyToNull(cmd.hiddenPartText()));
        item.setRequirementText(emptyToNull(cmd.requirementText()));
    }

    private List<StdHandbookItemRel> toRelEntities(String itemId, List<StdHandbookItemRelCmd> rels) {
        List<StdHandbookItemRel> entities = new ArrayList<>();
        if (rels == null) {
            return entities;
        }
        for (StdHandbookItemRelCmd rel : rels) {
            StdHandbookItemRel entity = new StdHandbookItemRel();
            entity.setId(newId());
            entity.setItemId(itemId);
            entity.setRelType(rel.relType());
            entity.setRelId(rel.relId());
            entity.setRelCode(rel.relCode());
            entity.setRelName(rel.relName());
            entities.add(entity);
        }
        return entities;
    }

    private List<StdHandbookItemRel> copyRels(String sourceItemId, String newItemId) {
        List<StdHandbookItemRel> copies = new ArrayList<>();
        for (StdHandbookItemRel rel : itemRepository.listRels(sourceItemId)) {
            StdHandbookItemRel copy = new StdHandbookItemRel();
            copy.setId(newId());
            copy.setItemId(newItemId);
            copy.setRelType(rel.getRelType());
            copy.setRelId(rel.getRelId());
            copy.setRelCode(rel.getRelCode());
            copy.setRelName(rel.getRelName());
            copies.add(copy);
        }
        return copies;
    }

    private void copyItem(StdHandbookItemDetail detail, StdHandbookItem item) {
        detail.setId(item.getId());
        detail.setHandbookId(item.getHandbookId());
        detail.setSerialNo(item.getSerialNo());
        detail.setBizNodeId(item.getBizNodeId());
        detail.setBizNodeName(item.getBizNodeName());
        detail.setBizPath(item.getBizPath());
        detail.setLevel1Biz(item.getLevel1Biz());
        detail.setLevel2Biz(item.getLevel2Biz());
        detail.setBizItemName(item.getBizItemName());
        detail.setPolicyRuleText(item.getPolicyRuleText());
        detail.setIcGuidelineText(item.getIcGuidelineText());
        detail.setComplianceText(item.getComplianceText());
        detail.setRiskCategoryText(item.getRiskCategoryText());
        detail.setHiddenPartText(item.getHiddenPartText());
        detail.setRequirementText(item.getRequirementText());
        detail.setKeyControlFlag(item.getKeyControlFlag());
        detail.setSourceType(item.getSourceType());
        detail.setStatus(item.getStatus());
        detail.setSnapshotHash(item.getSnapshotHash());
        detail.setSort(item.getSort());
    }

    private StdHandbook loadHandbook(String id) {
        StdHandbook handbook = handbookRepository.findById(id);
        if (handbook == null) {
            throw new ServiceException("AUD-STD-404 内控手册不存在", 404);
        }
        return handbook;
    }

    private StdHandbookItem loadItem(String id) {
        StdHandbookItem item = itemRepository.findById(id);
        if (item == null) {
            throw new ServiceException("AUD-STD-404 手册条目不存在", 404);
        }
        return item;
    }

    private static String canonicalText(StdHandbookItem item) {
        return String.join("|", nullSafe(item.getBizItemName()), nullSafe(item.getPolicyRuleText()),
                nullSafe(item.getIcGuidelineText()), nullSafe(item.getComplianceText()),
                nullSafe(item.getRiskCategoryText()), nullSafe(item.getRequirementText()));
    }

    private static String nullSafe(String v) {
        return v == null ? "" : v;
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception e) {
            throw new ServiceException("AUD-STD-500 快照摘要计算失败", 500);
        }
    }

    private static String emptyToNull(String value) {
        return hasText(value) ? value.trim() : null;
    }

    private static String requireText(String value, String field) {
        if (!hasText(value)) {
            throw new ServiceException("AUD-STD-400 " + field + "不能为空", 400);
        }
        return value.trim();
    }

    private static void stamp(StdHandbookItem item, String operator, boolean creating) {
        LocalDateTime now = LocalDateTime.now();
        if (creating) {
            item.setCreatedBy(operator);
            item.setCreatedAt(now);
            item.setVersion(1);
        }
        item.setUpdatedBy(operator);
        item.setUpdatedAt(now);
    }

    private static void stamp(StdHandbook handbook, String operator, boolean creating) {
        LocalDateTime now = LocalDateTime.now();
        if (creating) {
            handbook.setCreatedBy(operator);
            handbook.setCreatedAt(now);
            handbook.setVersion(1);
        }
        handbook.setUpdatedBy(operator);
        handbook.setUpdatedAt(now);
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
