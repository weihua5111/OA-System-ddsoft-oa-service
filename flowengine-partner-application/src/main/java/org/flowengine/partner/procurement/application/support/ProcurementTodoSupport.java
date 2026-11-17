package org.flowengine.partner.procurement.application.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.model.TenderCommitteeMember;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderExpertRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 门户待办派生支撑（契约 06 卷 §6.6/§6.9，identity 族 PendingTodo 形状）。
 * 20261117-chenweihua：待办为视图形状不建表（05 卷仅落地注册/审核，无账号/身份/待办表），
 * 由采购域真实待办状态派生——供应商：待审报名（applied/qualifying）+ 资格合格后未缴保证金；
 * 专家：委员会含本人且未出报告的评标；渠道商/生态伙伴无采购侧待办源 → 空态。
 * 派生待办恒为 open；dueAt 取标段截止；allTodos 供驾驶舱 identityMetrics 计数。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Component
@RequiredArgsConstructor
public class ProcurementTodoSupport {

    private final FeTenderRegistrationRepository registrationRepository;
    private final FeTenderDepositRepository depositRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderEvaluationRepository evaluationRepository;
    private final FeTenderSupplierRepository supplierRepository;
    private final FeTenderExpertRepository expertRepository;

    /** 供应商本人待办：待审报名 + 未缴保证金 */
    public List<PendingTodo> supplierTodos(Long supplierId) {
        List<PendingTodo> todos = new ArrayList<>();
        if (supplierId == null) {
            return todos;
        }
        String partyId = String.valueOf(supplierId);
        for (FeTenderRegistration reg : registrationRepository.selectBySupplierId(supplierId)) {
            FeTenderLot lot = lotRepository.selectById(reg.getLotId());
            String lotTitle = lot == null ? "" : lot.getTitle();
            String registerDeadline = lot == null ? null : lot.getRegisterDeadline();
            String bidDeadline = lot == null ? null : lot.getBidDeadline();
            String status = reg.getStatus();
            if ("applied".equals(status) || "qualifying".equals(status)) {
                todos.add(new PendingTodo().setId("td-sup-qualify-" + reg.getId())
                        .setRole("supplier").setPartyId(partyId).setType("qualify")
                        .setTitle("资格审查待处理：" + lotTitle).setDueAt(registerDeadline)
                        .setStatus("open").setLink("/procurement/workbench/bid"));
            }
            if ("qualified".equals(status)) {
                List<FeTenderDeposit> deposits = depositRepository.selectByRegistrationId(reg.getId());
                FeTenderDeposit dep = deposits.isEmpty() ? null : deposits.get(0);
                if (dep == null || "unpaid".equals(dep.getStatus())) {
                    todos.add(new PendingTodo().setId("td-sup-deposit-" + reg.getId())
                            .setRole("supplier").setPartyId(partyId).setType("deposit")
                            .setTitle("投标保证金待缴纳：" + lotTitle).setDueAt(bidDeadline)
                            .setStatus("open").setLink("/procurement/workbench/bid"));
                }
            }
        }
        return todos;
    }

    /** 专家/评委本人待办：委员会含本人且未出报告的评标 */
    public List<PendingTodo> expertTodos(Long expertId) {
        List<PendingTodo> todos = new ArrayList<>();
        if (expertId == null) {
            return todos;
        }
        String partyId = String.valueOf(expertId);
        for (FeTenderEvaluation eval : evaluationRepository.selectAll()) {
            if ("reported".equals(eval.getStatus())) {
                continue;
            }
            boolean member = ProcurementJsonText.readList(eval.getCommittee(), TenderCommitteeMember[].class)
                    .stream().anyMatch(m -> partyId.equals(m.getExpertId()));
            if (!member) {
                continue;
            }
            FeTenderLot lot = lotRepository.selectById(eval.getLotId());
            String lotTitle = lot == null ? "" : lot.getTitle();
            String bidDeadline = lot == null ? null : lot.getBidDeadline();
            todos.add(new PendingTodo().setId("td-exp-" + eval.getId())
                    .setRole("expert").setPartyId(partyId).setType("score")
                    .setTitle("评标打分待完成：" + lotTitle).setDueAt(bidDeadline)
                    .setStatus("open").setLink("/procurement/workbench/expert"));
        }
        return todos;
    }

    /** 按角色 + 主体派生待办（dealer/partner 无采购侧待办源 → 空态） */
    public List<PendingTodo> todosOf(String role, Long partyId) {
        if ("supplier".equals(role)) {
            return supplierTodos(partyId);
        }
        if ("expert".equals(role) || "judge".equals(role)) {
            return expertTodos(partyId);
        }
        return new ArrayList<>();
    }

    /** 全量派生待办（驾驶舱 identityMetrics 的 openTodos/overdueTodos 数据源） */
    public List<PendingTodo> allTodos() {
        List<PendingTodo> todos = new ArrayList<>();
        for (FeTenderSupplier supplier : supplierRepository.selectAll()) {
            todos.addAll(supplierTodos(supplier.getId()));
        }
        for (FeTenderExpert expert : expertRepository.selectAll()) {
            todos.addAll(expertTodos(expert.getId()));
        }
        return todos;
    }
}