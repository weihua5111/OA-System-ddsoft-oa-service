package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.entity.FePartnerCommission;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.domain.entity.FePartnerReconciliation;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.flowengine.partner.domain.entity.FePartnerStockReport;
import org.flowengine.partner.domain.entity.FePartnerTraining;
import org.flowengine.partner.domain.query.FePartnerMarketingCampaignQuery;
import org.flowengine.partner.domain.query.FePartnerPosImportQuery;
import org.flowengine.partner.domain.repository.FePartnerAuthorizationRepository;
import org.flowengine.partner.domain.repository.FePartnerCommissionRepository;
import org.flowengine.partner.domain.repository.FePartnerDealRegistrationRepository;
import org.flowengine.partner.domain.repository.FePartnerMarketingCampaignRepository;
import org.flowengine.partner.domain.repository.FePartnerPosImportRepository;
import org.flowengine.partner.domain.repository.FePartnerRebateSettlementRepository;
import org.flowengine.partner.domain.repository.FePartnerReconciliationRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerServiceTicketRepository;
import org.flowengine.partner.domain.repository.FePartnerStockReportRepository;
import org.flowengine.partner.domain.repository.FePartnerTrainingRepository;
import org.flowengine.partner.procurement.application.service.TenderPortalWorkspaceService;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.application.support.ProcurementTodoSupport;
import org.flowengine.partner.procurement.application.view.DealerWorkspaceView;
import org.flowengine.partner.procurement.application.view.PartnerWorkspaceView;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 渠道商/生态伙伴工作台只读服务实现（契约 06 卷 §6.6）。20261117-chenweihua：只注入既有伙伴 Repository 端口
 * + 待办支撑。20261117 审计优化（按最佳实践）：全部聚合源下推 DB 过滤，消除全表 500 截断——
 * id 源 POS/促销经 query.partnerId、工单经 selectAlive() 全量未删除（不分页）后按 partnerId 内存过滤兜底；
 * 名称源（库存/返利/对账/报备/分润/培训）经新增 selectByDealer/selectBySupplier/selectByPartner 精确名下推
 * （向后兼容新增查询方法，不改既有端口签名），DB 侧 eq 过滤后无需冗余内存过滤。
 * grade 取授权等级（FePartner 无 grade）；无授权 authStatus = 未申请；dealer/partner 无采购侧待办源 → 空态。
 */
@Slf4j
@Service("tenderPortalWorkspaceService")
@RequiredArgsConstructor
public class TenderPortalWorkspaceServiceImpl implements TenderPortalWorkspaceService {

    private static final int FETCH_PAGE_NUM = 1;
    private static final int FETCH_PAGE_SIZE = 500;

    private final FePartnerRepository partnerRepository;
    private final FePartnerAuthorizationRepository authorizationRepository;
    private final FePartnerStockReportRepository stockReportRepository;
    private final FePartnerPosImportRepository posImportRepository;
    private final FePartnerMarketingCampaignRepository marketingCampaignRepository;
    private final FePartnerRebateSettlementRepository rebateSettlementRepository;
    private final FePartnerReconciliationRepository reconciliationRepository;
    private final FePartnerDealRegistrationRepository dealRegistrationRepository;
    private final FePartnerCommissionRepository commissionRepository;
    private final FePartnerServiceTicketRepository serviceTicketRepository;
    private final FePartnerTrainingRepository trainingRepository;
    private final ProcurementTodoSupport todoSupport;

    @Override
    public DealerWorkspaceView dealerWorkspace(Long partnerId) {
        FePartner partner = partnerId == null ? null : partnerRepository.selectById(partnerId);
        if (partner == null) {
            return null;
        }
        String name = partner.getName();
        FePartnerAuthorization auth = firstAuth(partnerId);
        List<FePartnerStockReport> stock = stockReportRepository.selectByDealer(name);
        List<FePartnerPosImport> pos = posImportRepository
                .selectPage(FETCH_PAGE_NUM, FETCH_PAGE_SIZE, new FePartnerPosImportQuery().setPartnerId(partnerId)).getRows().stream()
                .filter(p -> Objects.equals(p.getPartnerId(), partnerId)).toList();
        List<FePartnerMarketingCampaign> campaigns = marketingCampaignRepository
                .selectPage(FETCH_PAGE_NUM, FETCH_PAGE_SIZE, new FePartnerMarketingCampaignQuery().setPartnerId(partnerId)).getRows().stream()
                .filter(c -> Objects.equals(c.getPartnerId(), partnerId)).toList();
        List<FePartnerRebateSettlement> rebates = rebateSettlementRepository.selectByDealer(name);
        List<FePartnerReconciliation> statements = reconciliationRepository.selectBySupplier(name);
        return new DealerWorkspaceView()
                .setPartnerId(String.valueOf(partnerId))
                .setPartnerName(name)
                .setGrade(auth == null ? "" : nz(auth.getGrade()))
                .setAuthStatus(auth == null ? "未申请" : auth.getStatus())
                .setAuthNo(auth == null ? "" : nz(auth.getAuthNo()))
                .setStockReportCount(stock.size())
                .setLastStockAt(maxPeriod(stock.stream().map(FePartnerStockReport::getPeriod).toList()))
                .setPosImportCount(pos.size())
                .setCampaignCount(campaigns.size())
                .setRebatePending((int) rebates.stream().filter(r -> "pending".equals(r.getStatus())).count())
                .setStatementCount(statements.size())
                .setTodos(todoSupport.todosOf("dealer", partnerId));
    }

    @Override
    public PartnerWorkspaceView partnerWorkspace(Long partnerId) {
        FePartner partner = partnerId == null ? null : partnerRepository.selectById(partnerId);
        if (partner == null) {
            return null;
        }
        String name = partner.getName();
        FePartnerAuthorization auth = firstAuth(partnerId);
        List<FePartnerDealRegistration> deals = dealRegistrationRepository.selectByPartner(name);
        List<FePartnerMarketingCampaign> campaigns = marketingCampaignRepository
                .selectPage(FETCH_PAGE_NUM, FETCH_PAGE_SIZE, new FePartnerMarketingCampaignQuery().setPartnerId(partnerId)).getRows().stream()
                .filter(c -> Objects.equals(c.getPartnerId(), partnerId)).toList();
        List<FePartnerCommission> commissions = commissionRepository.selectByPartner(name);
        List<FePartnerServiceTicket> tickets = serviceTicketRepository
                .selectAlive().stream() // 全量未删除（不分页）避免 500 截断，按 partnerId 内存过滤
                .filter(t -> Objects.equals(t.getPartnerId(), partnerId)).toList();
        List<FePartnerTraining> trainings = trainingRepository.selectByPartner(name);
        return new PartnerWorkspaceView()
                .setPartnerId(String.valueOf(partnerId))
                .setPartnerName(name)
                .setGrade(auth == null ? "" : nz(auth.getGrade()))
                .setDealCount(deals.size())
                .setLastDealAt(maxDateTime(deals.stream().map(FePartnerDealRegistration::getCreateTime).toList()))
                .setCampaignCount(campaigns.size())
                .setCommissionCount(commissions.size())
                .setCommissionPending((int) commissions.stream().filter(c -> "pending".equals(c.getStatus())).count())
                .setTicketOpen((int) tickets.stream().filter(t -> !"closed".equals(t.getStatus())).count())
                .setTrainingDone((int) trainings.stream().filter(t -> Boolean.TRUE.equals(t.getCertified())).count())
                .setTodos(todoSupport.todosOf("partner", partnerId));
    }

    private FePartnerAuthorization firstAuth(Long partnerId) {
        List<FePartnerAuthorization> auths = authorizationRepository.selectByPartnerId(partnerId);
        return auths.isEmpty() ? null : auths.get(0);
    }

    private static String maxPeriod(List<String> periods) {
        return periods.stream().filter(Objects::nonNull).max(String::compareTo).orElse("");
    }

    private static String maxDateTime(List<LocalDateTime> times) {
        return times.stream().filter(Objects::nonNull).max(LocalDateTime::compareTo)
                .map(ProcurementTime::formatDateTime).orElse("");
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}