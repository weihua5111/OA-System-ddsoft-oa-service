package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerSensitiveChangeCmd;
import org.flowengine.partner.application.cmd.PartnerSensitiveReviewCmd;
import org.flowengine.partner.application.service.FePartnerSensitiveChangeService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerChangeLogs;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.enums.PartnerSensitiveFieldTypeEnum;
import org.flowengine.partner.domain.enums.PartnerSensitiveStatusEnum;
import org.flowengine.partner.domain.query.FePartnerSensitiveChangeQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerSensitiveChangeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 伙伴敏感字段变更应用服务（契约 01 卷资源 sensitiveChange，owner 档子资源）。
 * 20261116-chenweihua：只注入 Repository 端口（敏感变更端口 + 主档端口 + 流水端口）。
 * 双人复核 + 冷静期 + 通知旧联系人（防 BEC 诈骗）。
 *
 * <p><b>五态流程</b>：pending →（approve）cooling →（期满）effective；pending →（reject）rejected。
 * approved 为前端类型保留值，现行演示流从 pending 直达 cooling，后端不另立同义值。
 *
 * <p><b>期满流转 = 读时惰性判定</b>（契约 §1.3 收敛）：list / detail / approve / reject 入口先 settle ——
 * cooling 且 effectAt&lt;=now → effective + 写主档敏感字段 + 写流水，不依赖定时任务。
 * 主档映射：tax_no→credit_code（全局唯一性查重）/ payee_name→name / bank_account→bank_account（迁移 26 新增列）。
 *
 * <p><b>通用 PUT 安全硬化</b>：仅 pending 可改 oldValue/newValue/reason/coolingHours；
 * 状态与审批字段永不接受客户端入参。审批人冲突用契约固定文案「审批人不能与申请人相同」（覆盖 demo 文案）。
 */
@Slf4j
@Service("partnerSensitiveChangeService")
@RequiredArgsConstructor
public class FePartnerSensitiveChangeServiceImpl implements FePartnerSensitiveChangeService {

    private final FePartnerSensitiveChangeRepository sensitiveChangeRepository;
    private final FePartnerRepository partnerRepository;
    private final FePartnerChangeLogRepository changeLogRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "变更申请不存在或已删除";
    private static final int DEFAULT_COOLING_HOURS = 24;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter EFFECT_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PageResult<FePartnerSensitiveChange> page(int pageNum, int pageSize, FePartnerSensitiveChangeQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerSensitiveChangeQuery effective = query == null ? new FePartnerSensitiveChangeQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        PageResult<FePartnerSensitiveChange> result =
                sensitiveChangeRepository.selectPage(num, size, effective, scopePartnerIds);
        // 读时惰性期满：列表入口先把到点的 cooling 记录流转掉，前端拿到的就是最新状态
        for (FePartnerSensitiveChange row : result.getRows()) {
            settle(row);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FePartnerSensitiveChange detail(Long id) {
        FePartnerSensitiveChange exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        settle(exist);
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerSensitiveChangeCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("变更申请信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (!PartnerSensitiveFieldTypeEnum.isValid(cmd.getFieldType())) {
            throw new ServiceException("不支持变更该字段");
        }
        if (StringUtils.isBlank(cmd.getNewValue())) {
            throw new ServiceException("请填写变更后的值");
        }
        FePartner parent = loadParentInScope(cmd.getPartnerId());
        if (sensitiveChangeRepository.selectPendingByPartnerIdAndFieldType(
                cmd.getPartnerId(), cmd.getFieldType()) != null) {
            throw new ServiceException("该字段已有待复核的变更申请，请先处理完再提新单");
        }
        validateDate(cmd.getSubmitTime(), "申请时间");

        FePartnerSensitiveChange entity = new FePartnerSensitiveChange();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setFieldType(cmd.getFieldType());
        // oldValue 缺省取主档当前值（demo 页面提交时携带当前值，后端兜底同口径）
        entity.setOldValue(StringUtils.isNotBlank(cmd.getOldValue())
                ? cmd.getOldValue() : currentSensitiveValue(parent, cmd.getFieldType()));
        entity.setNewValue(cmd.getNewValue().trim());
        entity.setReason(cmd.getReason());
        entity.setSubmitter(StringUtils.isNotBlank(cmd.getSubmitter())
                ? cmd.getSubmitter().trim() : PartnerAudit.nickName());
        entity.setSubmitTime(StringUtils.isNotBlank(cmd.getSubmitTime())
                ? cmd.getSubmitTime().trim() : LocalDate.now().format(DATE));
        entity.setCoolingHours(cmd.getCoolingHours() == null ? DEFAULT_COOLING_HOURS : cmd.getCoolingHours());
        // 后端强制初始化（入参即使携带也覆盖）：状态与审批字段只能由 approve/reject/期满流转写入
        entity.setStatus(PartnerSensitiveStatusEnum.PENDING.getCode());
        entity.setApprover("");
        entity.setApproveTime("");
        entity.setDualConfirmed(false);
        entity.setNotifyOldContact(false);
        entity.setEffectAt("");
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return sensitiveChangeRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerSensitiveChangeCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("变更申请 id 不能为空");
        }
        FePartnerSensitiveChange exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        assertParentScope(exist.getPartnerId());
        if (!PartnerSensitiveStatusEnum.PENDING.getCode().equals(exist.getStatus())) {
            throw new ServiceException("已处理的变更申请不可修改");
        }
        // 只允许改 oldValue/newValue/reason/coolingHours；其余字段（含状态/审批字段）永不触碰
        if (cmd.getOldValue() != null) {
            exist.setOldValue(cmd.getOldValue());
        }
        if (cmd.getNewValue() != null) {
            if (StringUtils.isBlank(cmd.getNewValue())) {
                throw new ServiceException("请填写变更后的值");
            }
            exist.setNewValue(cmd.getNewValue().trim());
        }
        if (cmd.getReason() != null) {
            exist.setReason(cmd.getReason());
        }
        if (cmd.getCoolingHours() != null) {
            exist.setCoolingHours(cmd.getCoolingHours());
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (sensitiveChangeRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的变更申请");
        }
        for (Long id : ids) {
            FePartnerSensitiveChange exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        sensitiveChangeRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String approve(PartnerSensitiveReviewCmd cmd) {
        FePartnerSensitiveChange exist = requireReviewable(cmd);
        int coolingHours = exist.getCoolingHours() == null ? DEFAULT_COOLING_HOURS : exist.getCoolingHours();
        LocalDateTime now = LocalDateTime.now();
        exist.setStatus(PartnerSensitiveStatusEnum.COOLING.getCode());
        exist.setApprover(cmd.getApprover().trim());
        exist.setApproveTime(now.toLocalDate().format(DATE));
        exist.setDualConfirmed(true);
        // 通知旧联系人在通过与驳回时都要触发（防 BEC 诈骗要点）；P0 以标记留痕，真实通道后续接入
        exist.setNotifyOldContact(true);
        exist.setEffectAt(now.plusHours(coolingHours).format(EFFECT_AT));
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(now);
        if (sensitiveChangeRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "已通过并进入 " + coolingHours + " 小时冷静期，届时生效";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reject(PartnerSensitiveReviewCmd cmd) {
        FePartnerSensitiveChange exist = requireReviewable(cmd);
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("驳回必须填写原因");
        }
        LocalDateTime now = LocalDateTime.now();
        exist.setStatus(PartnerSensitiveStatusEnum.REJECTED.getCode());
        exist.setApprover(cmd.getApprover().trim());
        exist.setApproveTime(now.toLocalDate().format(DATE));
        exist.setNotifyOldContact(true);
        // 驳回原因落 remark 留痕（不进 DTO）
        exist.setRemark(cmd.getReason().trim());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(now);
        if (sensitiveChangeRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "已驳回：" + cmd.getReason().trim();
    }

    // ==================== 内部工具 ====================

    private FePartnerSensitiveChange requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("变更申请 id 不能为空");
        }
        FePartnerSensitiveChange exist = sensitiveChangeRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        PartnerScopeGuard.assertScope(partnerRepository.selectById(partnerId));
    }

    private FePartner loadParentInScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
        return parent;
    }

    /**
     * approve/reject 共用前置：存在 + scope + 读时 settle + 三条校验
     * （approver 空 → approver==submitter → status!=pending，契约固定文案与校验序）。
     */
    private FePartnerSensitiveChange requireReviewable(PartnerSensitiveReviewCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("变更申请 id 不能为空");
        }
        FePartnerSensitiveChange exist = requireExists(cmd.getId());
        assertParentScope(exist.getPartnerId());
        settle(exist);
        if (StringUtils.isBlank(cmd.getApprover())) {
            throw new ServiceException("请填写审批人");
        }
        if (cmd.getApprover().trim().equals(exist.getSubmitter())) {
            throw new ServiceException("审批人不能与申请人相同");
        }
        if (!PartnerSensitiveStatusEnum.PENDING.getCode().equals(exist.getStatus())) {
            throw new ServiceException("该变更已处理，无需重复审批");
        }
        return exist;
    }

    /**
     * 读时惰性期满判定：cooling 且 effectAt&lt;=now → effective + 写主档 + 流水。
     * effectAt 解析失败不流转（留 warn，等下次入口或人工处理），不让一条脏数据卡死整个列表。
     */
    private void settle(FePartnerSensitiveChange entity) {
        if (entity == null || !PartnerSensitiveStatusEnum.COOLING.getCode().equals(entity.getStatus())) {
            return;
        }
        if (StringUtils.isBlank(entity.getEffectAt())) {
            return;
        }
        LocalDateTime effectAt;
        try {
            effectAt = LocalDateTime.parse(entity.getEffectAt().trim(), EFFECT_AT);
        } catch (DateTimeParseException e) {
            log.warn("[伙伴·敏感变更] effectAt 解析失败，跳过期满流转: id={}, effectAt={}",
                    entity.getId(), entity.getEffectAt());
            return;
        }
        if (effectAt.isAfter(LocalDateTime.now())) {
            return;
        }
        applyEffective(entity);
    }

    /** 期满生效：写主档敏感字段（tax_no 带全局唯一性查重）+ 状态 effective + 流水 */
    private void applyEffective(FePartnerSensitiveChange entity) {
        FePartner partner = partnerRepository.selectById(entity.getPartnerId());
        LocalDateTime now = LocalDateTime.now();
        if (partner == null) {
            // 主档已被删：变更本身仍置 effective（申请已走完流程），主档写入跳过并留痕
            log.warn("[伙伴·敏感变更] 期满生效时主档不存在，跳过主档写入: id={}, partnerId={}",
                    entity.getId(), entity.getPartnerId());
        } else {
            String newValue = entity.getNewValue() == null ? "" : entity.getNewValue().trim();
            String fieldType = entity.getFieldType();
            if (PartnerSensitiveFieldTypeEnum.TAX_NO.getCode().equals(fieldType)) {
                if (partnerRepository.countByCreditCode(newValue, partner.getId()) > 0) {
                    throw new ServiceException("信用代码已存在，请检查");
                }
                partner.setCreditCode(newValue);
            } else if (PartnerSensitiveFieldTypeEnum.PAYEE_NAME.getCode().equals(fieldType)) {
                partner.setName(newValue);
            } else if (PartnerSensitiveFieldTypeEnum.BANK_ACCOUNT.getCode().equals(fieldType)) {
                partner.setBankAccount(newValue);
            }
            partner.setUpdateBy(PartnerAudit.username());
            partner.setUpdateTime(now);
            if (partnerRepository.update(partner) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            changeLogRepository.insert(PartnerChangeLogs.of(entity.getPartnerId(), "敏感变更",
                    PartnerSensitiveFieldTypeEnum.labelOf(fieldType),
                    entity.getOldValue(), entity.getNewValue(), null));
        }
        entity.setStatus(PartnerSensitiveStatusEnum.EFFECTIVE.getCode());
        entity.setUpdateBy(PartnerAudit.username());
        entity.setUpdateTime(now);
        if (sensitiveChangeRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    /** 主档当前敏感值（create 缺省 oldValue 用） */
    private String currentSensitiveValue(FePartner partner, String fieldType) {
        if (PartnerSensitiveFieldTypeEnum.TAX_NO.getCode().equals(fieldType)) {
            return partner.getCreditCode();
        }
        if (PartnerSensitiveFieldTypeEnum.PAYEE_NAME.getCode().equals(fieldType)) {
            return partner.getName();
        }
        if (PartnerSensitiveFieldTypeEnum.BANK_ACCOUNT.getCode().equals(fieldType)) {
            return partner.getBankAccount();
        }
        return null;
    }

    private void validateDate(String value, String label) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        try {
            LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }
}