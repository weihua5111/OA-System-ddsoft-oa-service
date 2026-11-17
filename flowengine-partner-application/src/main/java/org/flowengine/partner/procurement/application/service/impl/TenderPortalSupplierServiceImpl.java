package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.TenderPortalSupplierService;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.support.ProcurementPageSupport;
import org.flowengine.partner.procurement.application.support.ProcurementTodoSupport;
import org.flowengine.partner.procurement.application.view.OpenLotView;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.application.view.SupplierBidView;
import org.flowengine.partner.procurement.application.view.SupplierDepositView;
import org.flowengine.partner.procurement.application.view.SupplierRegistrationView;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.enums.TenderCategoryEnum;
import org.flowengine.partner.procurement.domain.model.TenderClarification;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 供应商工作台只读服务实现（契约 06 卷 §6.6）。20261117-chenweihua：只注入 Repository 端口 + 待办支撑；
 * 全部按 supplierId 服务端过滤（P8：A 查 B 返回空）；channel 转文案；保证金经报名关联聚合；
 * 可参与标段按品类准入 + 黑名单判定 eligible，预算只给 budgetHint。
 */
@Slf4j
@Service("tenderPortalSupplierService")
@RequiredArgsConstructor
public class TenderPortalSupplierServiceImpl implements TenderPortalSupplierService {

    private final FeTenderRegistrationRepository registrationRepository;
    private final FeTenderBidRepository bidRepository;
    private final FeTenderDepositRepository depositRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderProjectRepository projectRepository;
    private final FeTenderSupplierRepository supplierRepository;
    private final ProcurementTodoSupport todoSupport;

    @Override
    public PageResult<SupplierRegistrationView> registrations(int pageNum, int pageSize, Long supplierId) {
        Map<Long, FeTenderProject> projects = projectMap();
        Map<Long, FeTenderLot> lots = lotMap();
        List<SupplierRegistrationView> list = new ArrayList<>();
        for (FeTenderRegistration r : regsOf(supplierId)) {
            FeTenderProject project = projects.get(r.getProjectId());
            FeTenderLot lot = lots.get(r.getLotId());
            List<FeTenderDeposit> deposits = depositRepository.selectByRegistrationId(r.getId());
            FeTenderDeposit dep = deposits.isEmpty() ? null : deposits.get(0);
            list.add(new SupplierRegistrationView()
                    .setRegistrationId(String.valueOf(r.getId()))
                    .setLotId(String.valueOf(r.getLotId()))
                    .setProjectName(project == null ? "" : nz(project.getName()))
                    .setLotTitle(lot == null ? "" : nz(lot.getTitle()))
                    .setStatus(r.getStatus())
                    .setAppliedAt(r.getAppliedAt())
                    .setChannel("invited".equals(r.getChannel()) ? "定向邀请" : "公开报名")
                    .setRejectReason(r.getRejectReason())
                    .setDepositStatus(dep == null ? "unpaid" : dep.getStatus())
                    .setDepositAmount(dep == null || dep.getAmount() == null ? BigDecimal.ZERO : dep.getAmount())
                    .setDepositCapRatio(dep == null || dep.getCapRatio() == null ? BigDecimal.ZERO : dep.getCapRatio()));
        }
        return ProcurementPageSupport.paginate(list, pageNum, pageSize);
    }

    @Override
    public PageResult<SupplierBidView> bids(int pageNum, int pageSize, Long supplierId) {
        Map<Long, FeTenderProject> projects = projectMap();
        Map<Long, FeTenderLot> lots = lotMap();
        List<SupplierBidView> list = new ArrayList<>();
        if (supplierId != null) {
            for (FeTenderBid b : bidRepository.selectBySupplierId(supplierId)) {
                FeTenderProject project = projects.get(b.getProjectId());
                FeTenderLot lot = lots.get(b.getLotId());
                list.add(new SupplierBidView()
                        .setBidId(String.valueOf(b.getId()))
                        .setLotId(String.valueOf(b.getLotId()))
                        .setProjectName(project == null ? "" : nz(project.getName()))
                        .setLotTitle(lot == null ? "" : nz(lot.getTitle()))
                        .setStatus(b.getStatus())
                        .setVersion(b.getVersion())
                        .setTechFile(b.getTechFile())
                        .setBizFile(b.getBizFile())
                        .setSubmittedAt(b.getSubmittedAt())
                        .setQuoteAmount(b.getQuoteAmount() == null ? BigDecimal.ZERO : b.getQuoteAmount())
                        .setClarifications(ProcurementJsonText.readList(b.getClarifications(), TenderClarification[].class))
                        .setRejectReason(b.getRejectReason()));
            }
        }
        return ProcurementPageSupport.paginate(list, pageNum, pageSize);
    }

    @Override
    public PageResult<SupplierDepositView> deposits(int pageNum, int pageSize, Long supplierId) {
        Map<Long, FeTenderProject> projects = projectMap();
        Map<Long, FeTenderRegistration> regMap = new HashMap<>();
        Set<Long> regIds = new HashSet<>();
        for (FeTenderRegistration r : regsOf(supplierId)) {
            regMap.put(r.getId(), r);
            regIds.add(r.getId());
        }
        List<SupplierDepositView> list = new ArrayList<>();
        for (FeTenderDeposit d : depositRepository.selectAll()) {
            if (!regIds.contains(d.getRegistrationId())) {
                continue;
            }
            FeTenderRegistration reg = regMap.get(d.getRegistrationId());
            FeTenderProject project = reg == null ? null : projects.get(reg.getProjectId());
            list.add(new SupplierDepositView()
                    .setDepositId(String.valueOf(d.getId()))
                    .setRegistrationId(String.valueOf(d.getRegistrationId()))
                    .setLotId(reg == null ? "" : String.valueOf(reg.getLotId()))
                    .setProjectName(project == null ? "" : nz(project.getName()))
                    .setMethod(d.getMethod())
                    .setAmount(d.getAmount() == null ? BigDecimal.ZERO : d.getAmount())
                    .setCapRatio(d.getCapRatio() == null ? BigDecimal.ZERO : d.getCapRatio())
                    .setStatus(d.getStatus())
                    .setPaidAt(d.getPaidAt())
                    .setRefundDueAt(d.getRefundDueAt())
                    .setRefundedAt(d.getRefundedAt())
                    .setInterest(d.getInterest() == null ? BigDecimal.ZERO : d.getInterest()));
        }
        return ProcurementPageSupport.paginate(list, pageNum, pageSize);
    }

    @Override
    public PageResult<OpenLotView> openLots(int pageNum, int pageSize, Long supplierId) {
        FeTenderSupplier supplier = supplierId == null ? null : supplierRepository.selectById(supplierId);
        List<String> categories = supplier == null ? new ArrayList<>()
                : ProcurementJsonText.readList(supplier.getCategories(), String[].class);
        boolean blacklisted = supplier != null && Boolean.TRUE.equals(supplier.getBlacklisted());
        Set<Long> registeredLotIds = new HashSet<>();
        for (FeTenderRegistration r : regsOf(supplierId)) {
            registeredLotIds.add(r.getLotId());
        }
        Map<Long, FeTenderProject> projects = projectMap();
        List<OpenLotView> list = new ArrayList<>();
        for (FeTenderLot lot : lotRepository.selectAll()) {
            FeTenderProject project = projects.get(lot.getProjectId());
            String category = project == null ? "goods_operating" : project.getCategory();
            boolean eligible = supplier != null && !blacklisted && categories.contains(category);
            String reason = null;
            if (blacklisted) {
                reason = "该供应商在风险黑名单内";
            } else if (!eligible) {
                reason = "不覆盖该项目的品类准入范围";
            }
            list.add(new OpenLotView()
                    .setLotId(String.valueOf(lot.getId()))
                    .setProjectId(String.valueOf(lot.getProjectId()))
                    .setProjectName(project == null ? "" : nz(project.getName()))
                    .setLotNo(lot.getLotNo())
                    .setLotTitle(lot.getTitle())
                    .setCategory(category)
                    .setCategoryName(project == null ? "" : TenderCategoryEnum.labelOf(project.getCategory()))
                    .setRegisterDeadline(lot.getRegisterDeadline())
                    .setBidDeadline(lot.getBidDeadline())
                    .setBudgetHint(ProcurementCalc.budgetHint(lot.getBudget()))
                    .setRegistered(registeredLotIds.contains(lot.getId()))
                    .setEligible(eligible)
                    .setIneligibleReason(reason));
        }
        return ProcurementPageSupport.paginate(list, pageNum, pageSize);
    }

    @Override
    public PageResult<PendingTodo> todos(int pageNum, int pageSize, Long supplierId) {
        return ProcurementPageSupport.paginate(todoSupport.supplierTodos(supplierId), pageNum, pageSize);
    }

    private List<FeTenderRegistration> regsOf(Long supplierId) {
        return supplierId == null ? new ArrayList<>() : registrationRepository.selectBySupplierId(supplierId);
    }

    private Map<Long, FeTenderProject> projectMap() {
        Map<Long, FeTenderProject> map = new HashMap<>();
        for (FeTenderProject p : projectRepository.selectAll()) {
            map.put(p.getId(), p);
        }
        return map;
    }

    private Map<Long, FeTenderLot> lotMap() {
        Map<Long, FeTenderLot> map = new HashMap<>();
        for (FeTenderLot l : lotRepository.selectAll()) {
            map.put(l.getId(), l);
        }
        return map;
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}