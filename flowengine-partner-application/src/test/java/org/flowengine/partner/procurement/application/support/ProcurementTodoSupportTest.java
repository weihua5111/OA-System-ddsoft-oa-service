package org.flowengine.partner.procurement.application.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderExpertRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 门户待办派生支撑契约口径测试（契约 06 卷 §6.6/§6.9）。
 * 20261117-chenweihua：钉住供应商待审报名/未缴保证金两类派生、专家委员会含本人且未出报告、
 * 待办恒 open、id 前缀规则、dueAt 取标段截止、dealer/partner 空态、allTodos 全量聚合。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ProcurementTodoSupportTest {

    private final FeTenderRegistrationRepository registrationRepo = mock(FeTenderRegistrationRepository.class);
    private final FeTenderDepositRepository depositRepo = mock(FeTenderDepositRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderEvaluationRepository evaluationRepo = mock(FeTenderEvaluationRepository.class);
    private final FeTenderSupplierRepository supplierRepo = mock(FeTenderSupplierRepository.class);
    private final FeTenderExpertRepository expertRepo = mock(FeTenderExpertRepository.class);
    private final ProcurementTodoSupport support = new ProcurementTodoSupport(
            registrationRepo, depositRepo, lotRepo, evaluationRepo, supplierRepo, expertRepo);

    @Test
    void 供应商_待审报名派生资格审查待办() {
        when(registrationRepo.selectBySupplierId(95301L)).thenReturn(List.of(
                new FeTenderRegistration().setId(95501L).setLotId(95101L).setStatus("applied"),
                new FeTenderRegistration().setId(95502L).setLotId(95101L).setStatus("qualifying"),
                new FeTenderRegistration().setId(95503L).setLotId(95101L).setStatus("rejected")));
        when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setTitle("标段一")
                .setRegisterDeadline("2026-11-20 09:00:00").setBidDeadline("2026-11-25 09:00:00"));
        List<PendingTodo> todos = support.supplierTodos(95301L);
        assertEquals(2, todos.size());
        PendingTodo first = todos.get(0);
        assertEquals("td-sup-qualify-95501", first.getId());
        assertEquals("supplier", first.getRole());
        assertEquals("95301", first.getPartyId());
        assertEquals("qualify", first.getType());
        assertEquals("资格审查待处理：标段一", first.getTitle());
        assertEquals("2026-11-20 09:00:00", first.getDueAt());
        assertEquals("open", first.getStatus());
        assertEquals("/procurement/workbench/bid", first.getLink());
        assertEquals("td-sup-qualify-95502", todos.get(1).getId());
    }

    @Test
    void 供应商_资格合格后未缴保证金派生待办() {
        when(registrationRepo.selectBySupplierId(95301L)).thenReturn(List.of(
                new FeTenderRegistration().setId(95501L).setLotId(95101L).setStatus("qualified"),
                new FeTenderRegistration().setId(95502L).setLotId(95101L).setStatus("qualified"),
                new FeTenderRegistration().setId(95503L).setLotId(95101L).setStatus("qualified")));
        when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setTitle("标段一")
                .setRegisterDeadline("2026-11-20 09:00:00").setBidDeadline("2026-11-25 09:00:00"));
        when(depositRepo.selectByRegistrationId(95501L)).thenReturn(List.of());
        when(depositRepo.selectByRegistrationId(95502L)).thenReturn(List.of(
                new FeTenderDeposit().setStatus("unpaid")));
        when(depositRepo.selectByRegistrationId(95503L)).thenReturn(List.of(
                new FeTenderDeposit().setStatus("paid")));
        List<PendingTodo> todos = support.supplierTodos(95301L);
        assertEquals(2, todos.size());
        assertEquals("td-sup-deposit-95501", todos.get(0).getId());
        assertEquals("deposit", todos.get(0).getType());
        assertEquals("投标保证金待缴纳：标段一", todos.get(0).getTitle());
        assertEquals("2026-11-25 09:00:00", todos.get(0).getDueAt());
        assertEquals("td-sup-deposit-95502", todos.get(1).getId());
    }

    @Test
    void 供应商_空主体不查库() {
        assertTrue(support.supplierTodos(null).isEmpty());
        verifyNoInteractions(registrationRepo, depositRepo, lotRepo);
    }

    @Test
    void 专家_委员会含本人且未出报告() {
        String committee = "[{\"expertId\":\"95401\",\"role\":\"member\"},{\"expertId\":\"95402\",\"role\":\"chair\"}]";
        when(evaluationRepo.selectAll()).thenReturn(List.of(
                new FeTenderEvaluation().setId(95901L).setLotId(95101L).setStatus("reviewing").setCommittee(committee),
                new FeTenderEvaluation().setId(95902L).setLotId(95101L).setStatus("reported").setCommittee(committee),
                new FeTenderEvaluation().setId(95903L).setLotId(95102L).setStatus("reviewing")
                        .setCommittee("[{\"expertId\":\"95402\"}]")));
        when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setTitle("标段一")
                .setBidDeadline("2026-11-25 09:00:00"));
        List<PendingTodo> todos = support.expertTodos(95401L);
        assertEquals(1, todos.size());
        PendingTodo todo = todos.get(0);
        assertEquals("td-exp-95901", todo.getId());
        assertEquals("expert", todo.getRole());
        assertEquals("95401", todo.getPartyId());
        assertEquals("score", todo.getType());
        assertEquals("评标打分待完成：标段一", todo.getTitle());
        assertEquals("2026-11-25 09:00:00", todo.getDueAt());
        assertEquals("open", todo.getStatus());
        assertEquals("/procurement/workbench/expert", todo.getLink());
    }

    @Test
    void 角色分发_渠道商与伙伴空态() {
        assertTrue(support.todosOf("dealer", 9001L).isEmpty());
        assertTrue(support.todosOf("partner", 9002L).isEmpty());
        assertTrue(support.todosOf("guest", null).isEmpty());
        verifyNoInteractions(registrationRepo, depositRepo, lotRepo, evaluationRepo);
    }

    @Test
    void 全量待办_供应商与专家聚合() {
        when(supplierRepo.selectAll()).thenReturn(List.of(new FeTenderSupplier().setId(95301L)));
        when(expertRepo.selectAll()).thenReturn(List.of(new FeTenderExpert().setId(95401L)));
        when(registrationRepo.selectBySupplierId(95301L)).thenReturn(List.of(
                new FeTenderRegistration().setId(95501L).setLotId(95101L).setStatus("applied")));
        when(evaluationRepo.selectAll()).thenReturn(List.of(
                new FeTenderEvaluation().setId(95901L).setLotId(95101L).setStatus("reviewing")
                        .setCommittee("[{\"expertId\":\"95401\"}]")));
        when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setTitle("标段一")
                .setRegisterDeadline("2026-11-20 09:00:00").setBidDeadline("2026-11-25 09:00:00"));
        List<PendingTodo> todos = support.allTodos();
        assertEquals(2, todos.size());
        assertEquals("td-sup-qualify-95501", todos.get(0).getId());
        assertEquals("td-exp-95901", todos.get(1).getId());
    }
}
