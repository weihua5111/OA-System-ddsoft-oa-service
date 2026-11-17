package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderDepositRegisterCmd;
import org.flowengine.partner.procurement.application.cmd.TenderDepositRefundCmd;
import org.flowengine.partner.procurement.application.service.FeTenderDepositService;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.query.FeTenderDepositQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 投标保证金应用服务实现（契约 06 卷 §6.5.1/§6.5.2）。20261117-chenweihua：只注入 Repository 端口 + 审计支撑。
 * 缴纳校验序：报名→项目→金额>0→上限（估算价×2%+容差）→保证金记录存在；退还仅已核验，利息 4 位。
 */
@Slf4j
@Service("tenderDepositService")
@RequiredArgsConstructor
public class FeTenderDepositServiceImpl implements FeTenderDepositService {

    private final FeTenderDepositRepository depositRepository;
    private final FeTenderRegistrationRepository registrationRepository;
    private final FeTenderProjectRepository projectRepository;
    private final ProcurementAuditSupport auditSupport;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderDeposit> pageDeposit(int pageNum, int pageSize, FeTenderDepositQuery query) {
        return depositRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderDepositQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderDeposit register(TenderDepositRegisterCmd cmd) {
        Long registrationId = cmd == null ? null : cmd.getRegistrationId();
        FeTenderRegistration registration = registrationId == null ? null : registrationRepository.selectById(registrationId);
        if (registration == null) {
            throw auditSupport.blocked("supplier", "缴纳保证金", registrationId, "报名记录不存在");
        }
        FeTenderProject project = projectRepository.selectById(registration.getProjectId());
        if (project == null) {
            throw auditSupport.blocked("supplier", "缴纳保证金", registrationId, "项目数据不完整");
        }
        BigDecimal amount = cmd.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw auditSupport.blocked("supplier", "缴纳保证金", registrationId, "保证金金额必须大于 0");
        }
        BigDecimal capRaw = ProcurementCalc.depositCapRaw(project.getEstimate());
        if (amount.compareTo(capRaw.add(ProcurementCalc.CAP_TOLERANCE)) > 0) {
            String capDisplay = ProcurementCalc.depositCapDisplay(project.getEstimate()).toPlainString();
            throw auditSupport.blocked("supplier", "缴纳保证金", registrationId,
                    "保证金不得超过项目估算价的 2%（上限 " + capDisplay + " 万元）");
        }
        List<FeTenderDeposit> deposits = depositRepository.selectByRegistrationId(registrationId);
        if (deposits.isEmpty()) {
            throw auditSupport.blocked("supplier", "缴纳保证金", registrationId, "该报名未生成保证金记录");
        }
        FeTenderDeposit deposit = deposits.get(0);
        BigDecimal rounded = ProcurementCalc.round2(amount);
        deposit.setMethod(cmd.getMethod());
        deposit.setAmount(rounded);
        deposit.setCapRatio(ProcurementCalc.capRatio(rounded, project.getEstimate()));
        deposit.setPaidAt(cmd.getPaidAt());
        deposit.setStatus("paid");
        deposit.setUpdateBy(PartnerAudit.username());
        deposit.setUpdateTime(LocalDateTime.now());
        depositRepository.update(deposit);
        auditSupport.record("supplier", "缴纳保证金", String.valueOf(registrationId), "success");
        return deposit;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderDeposit refund(TenderDepositRefundCmd cmd) {
        Long depositId = cmd == null ? null : cmd.getDepositId();
        FeTenderDeposit deposit = depositId == null ? null : depositRepository.selectById(depositId);
        if (deposit == null) {
            throw auditSupport.blocked("buyer", "退还保证金", depositId, "保证金记录不存在");
        }
        if ("refunded".equals(deposit.getStatus())) {
            throw auditSupport.blocked("buyer", "退还保证金", depositId, "该保证金已退还");
        }
        if (!"verified".equals(deposit.getStatus())) {
            throw auditSupport.blocked("buyer", "退还保证金", depositId, "只有已核验的保证金可以退还");
        }
        deposit.setRefundedAt(ProcurementTime.nowTs());
        deposit.setInterest(ProcurementCalc.interest(deposit.getAmount()));
        deposit.setStatus("refunded");
        deposit.setUpdateBy(PartnerAudit.username());
        deposit.setUpdateTime(LocalDateTime.now());
        depositRepository.update(deposit);
        auditSupport.record("buyer", "退还保证金", String.valueOf(depositId), "success");
        return deposit;
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}