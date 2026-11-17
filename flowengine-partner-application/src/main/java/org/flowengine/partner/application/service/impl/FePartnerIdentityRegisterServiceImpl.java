package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerIdentityRegisterCmd;
import org.flowengine.partner.application.cmd.PartnerIdentityRegisterDecideCmd;
import org.flowengine.partner.application.service.FePartnerIdentityRegisterService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerJsonText;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIdentityRegister;
import org.flowengine.partner.domain.enums.PartnerRegisterStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerIdentityRegisterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 门户注册申请应用服务（契约 05 卷 §5.6 专项族 identity）。
 * 20261116-chenweihua：只注入 Repository 端口（注册端口）。注册前主体数据，无 partnerId / 无 qualified 闸。
 *
 * <p>注册逐字搬 demo submitRegister：主体名称必填（「请填写企业或机构名称」）；
 * 缺省 status=submitted、fixHistory=[]（05 卷补正属 06）、submittedAt=今日（日期粒度，register-status.vue slice(0,10)）；
 * attachments 经 PartnerJsonText 落 JSON text；admissionId 简化雪花单号 AD-{雪花}（跨域准入队列属 06，§5.13）。
 * RegisterInput.unifiedCode/contact 收入参但不落库（demo 忽略，Party 创建属 06）。出参注册申请实体（R&lt;RegisterRequest&gt;）。
 *
 * <p>审批逐字搬 demo decideRegister：申请存在（「注册申请不存在」）→ 驳回必填理由（「驳回必须写明理由」）；
 * decidedAt=今日、decidedBy=option.reviewer 否则当前登录态 PartnerAudit（demo 硬编码「准入审核员」改登录态）；
 * 通过 status=approved、conclusion=reason??「资料齐全，核验通过，已入库」；驳回 status=rejected、rejectReason=reason。
 * buildPartyFromRequest 落伙伴主档属 06 卷，05 不扩。动作冲突 update==0 → 乐观锁文案。
 */
@Slf4j
@Service("partnerIdentityRegisterService")
@RequiredArgsConstructor
public class FePartnerIdentityRegisterServiceImpl implements FePartnerIdentityRegisterService {

    private final FePartnerIdentityRegisterRepository registerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "注册申请不存在";
    private static final String ID_REQUIRED = "注册 id 不能为空";
    private static final String DEFAULT_CONCLUSION = "资料齐全，核验通过，已入库";

    @Override
    public PageResult<FePartnerIdentityRegister> page(int pageNum, int pageSize, String status) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return registerRepository.selectPage(num, size, status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FePartnerIdentityRegister register(PartnerIdentityRegisterCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("注册信息不能为空");
        }
        if (cmd.getPartyName() == null || cmd.getPartyName().isBlank()) {
            throw new ServiceException("请填写企业或机构名称");
        }
        LocalDate now = PortalTradeCalc.today();
        FePartnerIdentityRegister entity = new FePartnerIdentityRegister()
                .setRole(cmd.getRole())
                .setPartySnapshot(cmd.getPartyName().trim())
                .setAttachments(PartnerJsonText.writeStringList(cmd.getAttachments()))
                .setStatus(PartnerRegisterStatusEnum.SUBMITTED.getCode())
                .setFixHistory("[]")
                .setSubmittedAt(PortalTradeCalc.formatDate(now))
                .setAdmissionId("AD-" + SnowflakeIdUtils.nextIdStr())
                .setVersion(1);
        stampCreate(entity);
        registerRepository.insert(entity);
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FePartnerIdentityRegister decide(Long id, PartnerIdentityRegisterDecideCmd cmd) {
        if (id == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerIdentityRegister request = registerRepository.selectById(id);
        if (request == null) {
            throw new ServiceException(NOT_FOUND);
        }
        if (cmd == null) {
            throw new ServiceException("审批信息不能为空");
        }
        if (cmd.getPassed() == null) {
            throw new ServiceException("审批结论不能为空");
        }
        boolean passed = cmd.getPassed();
        PartnerIdentityRegisterDecideCmd.Option option = cmd.getOption();
        String reason = option == null ? null : option.getReason();
        String reviewer = option != null && option.getReviewer() != null && !option.getReviewer().isBlank()
                ? option.getReviewer() : PartnerAudit.username();
        if (!passed && (reason == null || reason.isBlank())) {
            throw new ServiceException("驳回必须写明理由");
        }
        LocalDate now = PortalTradeCalc.today();
        request.setDecidedAt(PortalTradeCalc.formatDate(now));
        request.setDecidedBy(reviewer);
        if (passed) {
            request.setStatus(PartnerRegisterStatusEnum.APPROVED.getCode());
            request.setConclusion(reason == null || reason.isBlank() ? DEFAULT_CONCLUSION : reason);
        } else {
            request.setStatus(PartnerRegisterStatusEnum.REJECTED.getCode());
            request.setRejectReason(reason);
        }
        stampUpdate(request);
        if (registerRepository.update(request) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return request;
    }

    // ==================== 内部工具 ====================

    private void stampCreate(FePartnerIdentityRegister x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerIdentityRegister x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }
}