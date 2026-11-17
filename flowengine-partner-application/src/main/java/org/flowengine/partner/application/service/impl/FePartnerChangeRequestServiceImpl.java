package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerChangeImplementCmd;
import org.flowengine.partner.application.cmd.PartnerChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerChangeSubmitCmd;
import org.flowengine.partner.application.service.FePartnerChangeRequestService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeRequest;
import org.flowengine.partner.domain.enums.PartnerChangeImpactEnum;
import org.flowengine.partner.domain.enums.PartnerChangeStatusEnum;
import org.flowengine.partner.domain.enums.PartnerChangeTypeEnum;
import org.flowengine.partner.domain.query.FePartnerChangeRequestQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeRequestRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 变更申请应用服务实现（契约 05 卷 §5.9 专项族 change / 附录 A.100.21，真源 demo/change.ts）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律），另注入既有 partner 端口解析提交文案伙伴简称（不改它）。
 * 状态机 pending →（review）approved/rejected；approved →（implement）implemented。业务规则逐条复刻 demo：
 * submit 必填门禁 join 文案（type/impact 按附录必填枚举校验，比 demo 严，插入位置 type 在 partnerId 后、impact 在 reason 后）、
 * 编号 CR-年份-完整雪花（demo 尾 4 位会碰撞）、缺省 pending、提交日期当日、trim 标题/原因/提交人/分类、fieldName/oldValue/newValue trim||null；
 * review 仅待审批（合并 not-found）、审批人≠提交人 + 意见必填 + 结论枚举校验（后端加）；
 * implement 仅已批准、生效日期 + 实施说明 + 实施人必填（operator 只校验不落库）。</p>
 *
 * <p>返回口径：submit 返回成功文案（demo 返回 boolean 非 id，契约明列文案 ⇒ R.okMsg）；review 契约未列文案 ⇒ void；
 * implement 返回「变更 {changeNo} 已实施，生效日期 {effectiveDate}」。无 version，update 不做乐观锁（update==0 仅防并发删除）。</p>
 */
@Slf4j
@Service("partnerChangeRequestService")
@RequiredArgsConstructor
public class FePartnerChangeRequestServiceImpl implements FePartnerChangeRequestService {

    private final FePartnerChangeRequestRepository changeRequestRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Override
    public PageResult<FePartnerChangeRequest> pageChange(int pageNum, int pageSize, FePartnerChangeRequestQuery query) {
        return changeRequestRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FePartnerChangeRequestQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String submit(PartnerChangeSubmitCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("变更提交信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (cmd.getPartnerId() == null) {
            issues.add("请选择伙伴");
        }
        if (!PartnerChangeTypeEnum.isValid(cmd.getType())) {
            issues.add("请选择变更类型");
        }
        if (isBlank(cmd.getCategory())) {
            issues.add("请选择变更分类");
        }
        if (isBlank(cmd.getTitle())) {
            issues.add("请填写变更标题");
        }
        if (isBlank(cmd.getReason())) {
            issues.add("请填写变更原因");
        }
        if (!PartnerChangeImpactEnum.isValid(cmd.getImpact())) {
            issues.add("请选择影响程度");
        }
        if (isBlank(cmd.getSubmitter())) {
            issues.add("请填写提交人");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("变更提交被拦截：" + String.join("；", issues));
        }
        FePartnerChangeRequest entity = new FePartnerChangeRequest()
                .setChangeNo("CR-" + PortalTradeCalc.today().getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(cmd.getPartnerId())
                .setType(cmd.getType())
                .setCategory(cmd.getCategory().trim())
                .setTitle(cmd.getTitle().trim())
                .setFieldName(trimToNull(cmd.getFieldName()))
                .setOldValue(trimToNull(cmd.getOldValue()))
                .setNewValue(trimToNull(cmd.getNewValue()))
                .setReason(cmd.getReason().trim())
                .setImpact(cmd.getImpact())
                .setSubmitter(cmd.getSubmitter().trim())
                .setSubmittedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()))
                .setStatus(PartnerChangeStatusEnum.PENDING.getCode());
        stampCreate(entity);
        changeRequestRepository.insert(entity);
        return "变更已提交：" + partnerNameOf(cmd.getPartnerId()) + " · " + cmd.getTitle().trim() + "，等待审批";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long id, PartnerChangeReviewCmd cmd) {
        FePartnerChangeRequest c = id == null ? null : changeRequestRepository.selectById(id);
        if (c == null || !PartnerChangeStatusEnum.PENDING.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有待审批的变更可以审批");
        }
        if (cmd == null) {
            throw new ServiceException("审批信息不能为空");
        }
        if (!PartnerChangeStatusEnum.APPROVED.getCode().equals(cmd.getDecision())
                && !PartnerChangeStatusEnum.REJECTED.getCode().equals(cmd.getDecision())) {
            throw new ServiceException("请选择审批结论");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getApprover())) {
            issues.add("请填写审批人");
        } else if (cmd.getApprover().trim().equals(c.getSubmitter())) {
            issues.add("审批人不能与提交人相同（不相容职务分离）");
        }
        if (isBlank(cmd.getOpinion())) {
            issues.add("请填写审批意见");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("审批被拦截：" + String.join("；", issues));
        }
        c.setStatus(cmd.getDecision());
        c.setApprover(cmd.getApprover().trim());
        c.setOpinion(cmd.getOpinion().trim());
        c.setApprovedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(c);
        if (changeRequestRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String implement(Long id, PartnerChangeImplementCmd cmd) {
        FePartnerChangeRequest c = id == null ? null : changeRequestRepository.selectById(id);
        if (c == null || !PartnerChangeStatusEnum.APPROVED.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有已批准的变更可以实施");
        }
        if (cmd == null) {
            throw new ServiceException("实施信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getEffectiveDate())) {
            issues.add("请选择生效日期");
        }
        if (isBlank(cmd.getImplementNote())) {
            issues.add("请填写实施说明");
        }
        if (isBlank(cmd.getOperator())) {
            issues.add("请填写实施人");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("实施被拦截：" + String.join("；", issues));
        }
        c.setStatus(PartnerChangeStatusEnum.IMPLEMENTED.getCode());
        c.setEffectiveDate(cmd.getEffectiveDate());
        c.setImplementNote(cmd.getImplementNote().trim());
        c.setImplementedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(c);
        if (changeRequestRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "变更 " + c.getChangeNo() + " 已实施，生效日期 " + cmd.getEffectiveDate();
    }

    // ==================== 内部工具 ====================

    /** 伙伴简称（demo partnerName：主档取 shortName，缺失回落伙伴 id） */
    private String partnerNameOf(Long partnerId) {
        FePartner p = partnerId == null ? null : partnerRepository.selectById(partnerId);
        if (p != null && !isBlank(p.getShortName())) {
            return p.getShortName();
        }
        return String.valueOf(partnerId);
    }

    private void stampCreate(FePartnerChangeRequest x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerChangeRequest x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}
