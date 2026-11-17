package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.procurement.application.cmd.TenderLotAwardCmd;
import org.flowengine.partner.procurement.application.cmd.TenderLotOpenCmd;
import org.flowengine.partner.procurement.application.service.impl.FeTenderLotServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.application.view.LotSummary;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.model.TenderOpeningItem;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderOpeningRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 标段应用服务契约口径测试（契约 06 卷 §6.5.1 摘要 + §6.5.2 开标/定标，P6 评标预建）。
 * 20261117-chenweihua：钉住摘要计算（savingAmount=限价−中标金额负取0）、开标唱标仅有效投标、
 * 投标转 opened、预建空评标记录（已有不重复）、定标守卫序与公示期 3 日、已有定标覆盖不新建。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderLotServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderRegistrationRepository registrationRepo = mock(FeTenderRegistrationRepository.class);
    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final FeTenderOpeningRepository openingRepo = mock(FeTenderOpeningRepository.class);
    private final FeTenderEvaluationRepository evaluationRepo = mock(FeTenderEvaluationRepository.class);
    private final FeTenderAwardRepository awardRepo = mock(FeTenderAwardRepository.class);
    private final FeTenderSupplierRepository supplierRepo = mock(FeTenderSupplierRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final ProcurementAuditSupport auditSupport = new ProcurementAuditSupport(auditRepo, bidRepo);
    private final FeTenderLotServiceImpl service = new FeTenderLotServiceImpl(
            lotRepo, projectRepo, registrationRepo, bidRepo, openingRepo, evaluationRepo, awardRepo, supplierRepo, auditSupport);

    // ==================== ① 摘要 ====================

    @Test
    void 摘要_未找到文案() {
        assertEquals("标段不存在",
                assertThrows(ServiceException.class, () -> service.summary(999999L)).getMessage());
    }

    @Test
    void 摘要_计数与节约额() {
        when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setCap(new BigDecimal("100")));
        when(registrationRepo.selectByLotId(95101L)).thenReturn(
                Arrays.asList(new FeTenderRegistration(), new FeTenderRegistration()));
        when(bidRepo.selectByLotId(95101L)).thenReturn(
                Arrays.asList(new FeTenderBid(), new FeTenderBid(), new FeTenderBid()));
        when(evaluationRepo.selectByLotId(95101L)).thenReturn(new FeTenderEvaluation().setStatus("reported"));
        when(awardRepo.selectByLotId(95101L)).thenReturn(new FeTenderAward().setAwardAmount(new BigDecimal("90")));

        LotSummary summary = service.summary(95101L);
        assertEquals(2, summary.getRegistrationCount());
        assertEquals(3, summary.getBidCount());
        assertTrue(summary.getEvaluated());
        assertTrue(summary.getAwarded());
        assertEquals(new BigDecimal("10.00"), summary.getSavingAmount());
    }

    @Test
    void 摘要_无定标节约为零() {
        when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setCap(new BigDecimal("100")));
        LotSummary summary = service.summary(95101L);
        assertEquals(0, summary.getRegistrationCount());
        assertFalse(summary.getEvaluated());
        assertFalse(summary.getAwarded());
        assertEquals(0, summary.getSavingAmount().signum());
    }

    // ==================== ② 开标 ====================

    @Test
    void 开标_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("标段不存在",
                    assertThrows(ServiceException.class, () -> service.open(null)).getMessage());
            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L));
            when(openingRepo.selectByLotId(95101L)).thenReturn(List.of(new FeTenderOpening()));
            assertEquals("该标段已开标",
                    assertThrows(ServiceException.class, () -> service.open(openCmd(95101L))).getMessage());
        }
    }

    @Test
    void 开标_唱标仅有效投标与评标预建() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderLot lot = new FeTenderLot().setId(95101L).setProjectId(95001L)
                    .setEvalMethod("comprehensive").setWeights(ProcurementCalc.weightsOf("comprehensive")).setStatus("bidding");
            when(lotRepo.selectById(95101L)).thenReturn(lot);
            when(bidRepo.selectByLotId(95101L)).thenReturn(Arrays.asList(
                    new FeTenderBid().setId(95701L).setSupplierId(501L).setStatus("submitted").setQuoteAmount(new BigDecimal("90")),
                    new FeTenderBid().setId(95702L).setSupplierId(502L).setStatus("opened").setQuoteAmount(new BigDecimal("85")),
                    new FeTenderBid().setId(95703L).setSupplierId(503L).setStatus("withdrawn").setQuoteAmount(new BigDecimal("80"))));
            when(supplierRepo.selectById(501L)).thenReturn(new FeTenderSupplier().setId(501L).setName("华东电气"));
            when(supplierRepo.selectById(502L)).thenReturn(new FeTenderSupplier().setId(502L).setName("南方科技"));
            when(openingRepo.insert(any(FeTenderOpening.class))).thenAnswer(invocation -> {
                FeTenderOpening entity = invocation.getArgument(0);
                entity.setId(95801L);
                return 1;
            });
            when(projectRepo.selectById(95001L)).thenReturn(new FeTenderProject().setId(95001L).setStatus("bidding"));

            FeTenderOpening opening = service.open(openCmd(95101L));
            List<TenderOpeningItem> records = ProcurementJsonText.readList(opening.getRecords(), TenderOpeningItem[].class);
            assertEquals(2, records.size(), "撤回投标不进唱标");
            assertEquals("华东电气", records.get(0).getSupplierName());
            assertEquals(new BigDecimal("90"), records.get(0).getQuoteAmount());
            assertEquals("tester", opening.getHost());
            assertEquals("[]", opening.getDisqualified());
            verify(bidRepo, times(2)).update(any(FeTenderBid.class));
            assertEquals("opening", lot.getStatus());

            ArgumentCaptor<FeTenderEvaluation> evalCaptor = ArgumentCaptor.forClass(FeTenderEvaluation.class);
            verify(evaluationRepo).insert(evalCaptor.capture());
            FeTenderEvaluation prebuilt = evalCaptor.getValue();
            assertEquals("reviewing", prebuilt.getStatus());
            assertEquals("[]", prebuilt.getCommittee());
            assertEquals("[]", prebuilt.getScores());
            assertEquals("[]", prebuilt.getDeviations());
            assertEquals("comprehensive", prebuilt.getMethod());

            ArgumentCaptor<FeTenderAudit> auditCaptor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(auditCaptor.capture());
            assertEquals("success", auditCaptor.getValue().getResult());
            assertEquals("开标", auditCaptor.getValue().getAction());
        }
    }

    @Test
    void 开标_已有评标不重复预建() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderLot lot = new FeTenderLot().setId(95101L).setProjectId(95001L).setStatus("bidding");
            when(lotRepo.selectById(95101L)).thenReturn(lot);
            when(evaluationRepo.selectByLotId(95101L)).thenReturn(new FeTenderEvaluation().setStatus("reviewing"));
            when(openingRepo.insert(any(FeTenderOpening.class))).thenAnswer(invocation -> {
                FeTenderOpening entity = invocation.getArgument(0);
                entity.setId(95801L);
                return 1;
            });

            service.open(openCmd(95101L));
            verify(evaluationRepo, never()).insert(any(FeTenderEvaluation.class));
        }
    }

    // ==================== ③ 定标 ====================

    @Test
    void 定标_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("标段不存在",
                    assertThrows(ServiceException.class, () -> service.award(null)).getMessage());
            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L));
            assertEquals("评标报告未出具，不能定标",
                    assertThrows(ServiceException.class,
                            () -> service.award(awardCmd(95101L, 501L, new BigDecimal("88.5")))).getMessage());
            when(evaluationRepo.selectByLotId(95101L)).thenReturn(new FeTenderEvaluation().setStatus("reviewing"));
            assertEquals("评标报告未出具，不能定标",
                    assertThrows(ServiceException.class,
                            () -> service.award(awardCmd(95101L, 501L, new BigDecimal("88.5")))).getMessage());
            when(evaluationRepo.selectByLotId(95101L)).thenReturn(new FeTenderEvaluation().setStatus("reported"));
            assertEquals("中标金额必须大于 0",
                    assertThrows(ServiceException.class,
                            () -> service.award(awardCmd(95101L, 501L, BigDecimal.ZERO))).getMessage());
        }
    }

    @Test
    void 定标_公示三日与状态联动() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderLot lot = new FeTenderLot().setId(95101L).setProjectId(95001L).setStatus("awarding");
            when(lotRepo.selectById(95101L)).thenReturn(lot);
            when(evaluationRepo.selectByLotId(95101L)).thenReturn(new FeTenderEvaluation().setStatus("reported"));
            when(supplierRepo.selectById(501L)).thenReturn(new FeTenderSupplier().setId(501L).setName("华东电气"));
            when(projectRepo.selectById(95001L)).thenReturn(new FeTenderProject().setId(95001L).setStatus("awarding"));
            when(awardRepo.insert(any(FeTenderAward.class))).thenAnswer(invocation -> {
                FeTenderAward entity = invocation.getArgument(0);
                entity.setId(96001L);
                return 1;
            });

            FeTenderAward award = service.award(awardCmd(95101L, 501L, new BigDecimal("88.5")));
            assertEquals("publicity", award.getStatus());
            assertEquals(new BigDecimal("88.50"), award.getAwardAmount());
            assertEquals("华东电气", award.getSupplierName());
            assertEquals("tester", award.getApprovedBy());
            assertEquals(ProcurementTime.today(), award.getPublicityStart());
            assertEquals(ProcurementTime.plusDays(3), award.getPublicityEnd());
            assertEquals("[]", award.getObjections());
            assertEquals(501L, lot.getWinnerId());
            assertEquals("publicity", lot.getStatus());

            ArgumentCaptor<FeTenderProject> projectCaptor = ArgumentCaptor.forClass(FeTenderProject.class);
            verify(projectRepo).update(projectCaptor.capture());
            assertEquals("publicity", projectCaptor.getValue().getStatus());
        }
    }

    @Test
    void 定标_已有记录覆盖不新建() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderLot lot = new FeTenderLot().setId(95101L).setProjectId(95001L).setStatus("awarding");
            when(lotRepo.selectById(95101L)).thenReturn(lot);
            when(evaluationRepo.selectByLotId(95101L)).thenReturn(new FeTenderEvaluation().setStatus("reported"));
            FeTenderAward existing = new FeTenderAward().setId(96001L).setLotId(95101L).setStatus("objected");
            when(awardRepo.selectByLotId(95101L)).thenReturn(existing);

            FeTenderAward award = service.award(awardCmd(95101L, 501L, new BigDecimal("88.5")));
            assertEquals(96001L, award.getId());
            assertEquals("publicity", award.getStatus());
            verify(awardRepo).update(existing);
            verify(awardRepo, never()).insert(any(FeTenderAward.class));
        }
    }

    // ==================== 测试辅助 ====================

    private static TenderLotOpenCmd openCmd(Long lotId) {
        TenderLotOpenCmd cmd = new TenderLotOpenCmd();
        cmd.setLotId(lotId);
        return cmd;
    }

    private static TenderLotAwardCmd awardCmd(Long lotId, Long winnerId, BigDecimal amount) {
        TenderLotAwardCmd cmd = new TenderLotAwardCmd();
        cmd.setLotId(lotId);
        cmd.setWinnerId(winnerId);
        cmd.setAmount(amount);
        return cmd;
    }

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }
}