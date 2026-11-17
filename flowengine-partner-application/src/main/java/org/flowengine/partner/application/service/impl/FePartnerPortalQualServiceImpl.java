package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.cmd.PartnerPortalQualCmd;
import org.flowengine.partner.application.cmd.PartnerPortalQualResubmitCmd;
import org.flowengine.partner.application.service.FePartnerPortalQualService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalQual;
import org.flowengine.partner.domain.enums.PartnerQualStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerPortalQualRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 门户资质应用服务（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：只注入 Repository 端口（资质端口 + 主档端口）。
 *
 * <p>提交守卫序逐字搬 demo submitQual/checkQual：门户准入（合格伙伴，与 inquiry/order 门户闸一致适用）→
 * 校验外壳「资质提交被拦截：{逐条原因}」（资质名称 → 证照编号 → 附件 → 有效期晚于今天，分号拼接）→
 * 同伙伴同名审核中不重复提交（「「{name}」已有审核中的提交，请勿重复提交」）；
 * 缺省 pending/submittedAt=今日，name/qualNo/fileName trim。
 *
 * <p>驳回重提逐字搬 demo resubmitQual：仅驳回件可重提（「只有被驳回的资质可以重新提交」）；
 * 校验外壳「重新提交被拦截：{逐条原因}」（name 沿用原资质）；回 pending、submittedAt=今日、清空 reviewNote
 * （PO review_note 挂 ALWAYS，全局 NOT_NULL 会省略 null 列）。动作冲突 update==0 → 乐观锁文案。
 */
@Slf4j
@Service("partnerPortalQualService")
@RequiredArgsConstructor
public class FePartnerPortalQualServiceImpl implements FePartnerPortalQualService {

    private final FePartnerPortalQualRepository qualRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "资质不存在";
    private static final String ID_REQUIRED = "资质 id 不能为空";
    private static final String PORTAL_GATE_MSG = "只有「合格」状态的伙伴可以使用自助门户";

    @Override
    public PageResult<FePartnerPortalQual> page(int pageNum, int pageSize, Long partnerId) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return qualRepository.selectPage(num, size, partnerId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPortalQualCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("资质信息不能为空");
        }
        FePartner partner = cmd.getPartnerId() == null ? null : partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            throw new ServiceException("请选择伙伴");
        }
        if (!PartnerStatusEnum.QUALIFIED.getCode().equals(partner.getStatus())) {
            throw new ServiceException(PORTAL_GATE_MSG);
        }
        LocalDate now = PortalTradeCalc.today();
        List<String> issues = checkQual(cmd.getName(), cmd.getQualNo(), cmd.getValidTo(), cmd.getFileName(), now);
        if (!issues.isEmpty()) {
            throw new ServiceException("资质提交被拦截：" + String.join("；", issues));
        }
        String name = cmd.getName().trim();
        boolean dup = qualRepository.selectByPartner(cmd.getPartnerId()).stream()
                .anyMatch(q -> name.equals(q.getName()) && PartnerQualStatusEnum.PENDING.getCode().equals(q.getStatus()));
        if (dup) {
            throw new ServiceException("「" + name + "」已有审核中的提交，请勿重复提交");
        }
        FePartnerPortalQual entity = new FePartnerPortalQual()
                .setPartnerId(cmd.getPartnerId())
                .setName(name)
                .setQualNo(cmd.getQualNo().trim())
                .setValidTo(cmd.getValidTo())
                .setStatus(PartnerQualStatusEnum.PENDING.getCode())
                .setSubmittedAt(PortalTradeCalc.formatDate(now))
                .setFileName(cmd.getFileName().trim())
                .setVersion(1);
        stampCreate(entity);
        return qualRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resubmit(Long id, PartnerPortalQualResubmitCmd cmd) {
        if (id == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerPortalQual q = qualRepository.selectById(id);
        if (q == null) {
            throw new ServiceException(NOT_FOUND);
        }
        if (cmd == null) {
            throw new ServiceException("重提信息不能为空");
        }
        if (!PartnerQualStatusEnum.REJECTED.getCode().equals(q.getStatus())) {
            throw new ServiceException("只有被驳回的资质可以重新提交");
        }
        LocalDate now = PortalTradeCalc.today();
        List<String> issues = checkQual(q.getName(), cmd.getQualNo(), cmd.getValidTo(), cmd.getFileName(), now);
        if (!issues.isEmpty()) {
            throw new ServiceException("重新提交被拦截：" + String.join("；", issues));
        }
        q.setQualNo(cmd.getQualNo().trim());
        q.setValidTo(cmd.getValidTo());
        q.setFileName(cmd.getFileName().trim());
        q.setStatus(PartnerQualStatusEnum.PENDING.getCode());
        q.setSubmittedAt(PortalTradeCalc.formatDate(now));
        q.setReviewNote(null);
        stampUpdate(q);
        if (qualRepository.update(q) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "「" + q.getName() + "」已重新提交审核";
    }

    // ==================== 内部工具 ====================

    /** 资质校验（demo checkQual 逐字）：名称 → 证照编号 → 附件 → 有效期晚于今天（非法/空有效期按不通过） */
    private static List<String> checkQual(String name, String qualNo, String validTo, String fileName, LocalDate now) {
        List<String> issues = new ArrayList<>();
        if (name == null || name.trim().isEmpty()) {
            issues.add("请填写资质名称");
        }
        if (qualNo == null || qualNo.trim().isEmpty()) {
            issues.add("请填写证照编号");
        }
        if (fileName == null || fileName.trim().isEmpty()) {
            issues.add("请上传资质附件");
        }
        LocalDate validToDate = PortalTradeCalc.parseDate(validTo);
        if (validToDate == null || !validToDate.isAfter(now)) {
            issues.add("资质有效期必须晚于今天，过期证照不能提交");
        }
        return issues;
    }

    private void stampCreate(FePartnerPortalQual x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPortalQual x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }
}