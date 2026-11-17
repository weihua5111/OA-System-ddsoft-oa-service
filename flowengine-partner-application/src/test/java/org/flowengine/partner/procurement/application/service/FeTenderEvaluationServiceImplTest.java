package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.procurement.application.cmd.TenderEvaluationReportCmd;
import org.flowengine.partner.procurement.application.cmd.TenderEvaluationScoreCmd;
import org.flowengine.partner.procurement.application.service.impl.FeTenderEvaluationServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.model.TenderCommitteeMember;
import org.flowengine.partner.procurement.domain.model.TenderEvalScore;
import org.flowengine.partner.procurement.domain.model.TenderScoreDeviation;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 评标应用服务契约口径测试（契约 06 卷 §6.5.2 评审打分/出具报告）。
 * 20261117-chenweihua：钉住打分守卫序（委员会成员/报告已出具禁改）、加权总分、覆盖式 upsert、
 * 偏离度 warn 阈值与按 expertId upsert、报告全员完成门禁与推荐文案模板。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderEvaluationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FeTenderEvaluationRepository evaluationRepo = mock(FeTenderEvaluationRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final FeTenderSupplierRepository supplierRepo = mock(FeTenderSupplierRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final ProcurementAuditSupport auditSupport = new ProcurementAuditSupport(auditRepo, bidRepo);
    private final FeTenderEvaluationServiceImpl service = new FeTenderEvaluationServiceImpl(
            evaluationRepo, lotRepo, projectRepo, bidRepo, supplierRepo, auditSupport);

    // ==================== ① 打分守卫序 ====================

    @Test
    void 打分_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("评标记录不存在",
                    assertThrows(ServiceException.class, () -> service.score(null)).getMessage());

            FeTenderEvaluation evaluation = evaluationWithCommittee("reviewing", "[]");
            when(evaluationRepo.selectById(95901L)).thenReturn(evaluation);
            assertEquals("您不在本标段的评标委员会中",
                    assertThrows(ServiceException.class,
                            () -> service.score(scoreCmd(95901L, 95499L, 95701L))).getMessage());

            FeTenderEvaluation reported = evaluationWithCommittee("reported", "[]");
            when(evaluationRepo.selectById(95901L)).thenReturn(reported);
            assertEquals("评标报告已出具，不能再打分",
                    assertThrows(ServiceException.class,
                            () -> service.score(scoreCmd(95901L, 95401L, 95701L))).getMessage());
        }
    }

    // ==================== ② 打分计算与 upsert ====================

    @Test
    void 打分_加权总分与审计() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderEvaluation evaluation = evaluationWithCommittee("reviewing", "[]");
            when(evaluationRepo.selectById(95901L)).thenReturn(evaluation);

            TenderEvaluationScoreCmd cmd = scoreCmd(95901L, 95401L, 95701L);
            cmd.setPrice(new BigDecimal("80"));
            cmd.setTech(new BigDecimal("90"));
            cmd.setCommercial(new BigDecimal("70"));
            cmd.setDelivery(new BigDecimal("60"));
            TenderEvalScore score = service.score(cmd);
            assertEquals(new BigDecimal("80.00"), score.getTotal());
            assertEquals("scored", evaluation.getStatus());
            List<TenderEvalScore> scores = ProcurementJsonText.readList(evaluation.getScores(), TenderEvalScore[].class);
            assertEquals(1, scores.size());

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("expert", captor.getValue().getRole());
            assertEquals("评审打分", captor.getValue().getAction());
        }
    }

    @Test
    void 打分_同评委同投标覆盖式() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderEvaluation evaluation = evaluationWithCommittee("scored", "[]");
            evaluation.setScores(ProcurementJsonText.writeList(List.of(
                    new TenderEvalScore().setExpertId("95401").setBidId("95701").setTotal(new BigDecimal("70")))));
            when(evaluationRepo.selectById(95901L)).thenReturn(evaluation);

            TenderEvaluationScoreCmd cmd = scoreCmd(95901L, 95401L, 95701L);
            cmd.setPrice(new BigDecimal("80"));
            cmd.setTech(new BigDecimal("90"));
            cmd.setCommercial(new BigDecimal("70"));
            cmd.setDelivery(new BigDecimal("60"));
            service.score(cmd);
            List<TenderEvalScore> scores = ProcurementJsonText.readList(evaluation.getScores(), TenderEvalScore[].class);
            assertEquals(1, scores.size(), "覆盖不追加");
            assertEquals(new BigDecimal("80.00"), scores.get(0).getTotal());
        }
    }

    @Test
    void 打分_偏离warn与按评委upsert() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderEvaluation evaluation = evaluationWithCommittee("scored", "[]");
            evaluation.setScores(ProcurementJsonText.writeList(List.of(
                    new TenderEvalScore().setExpertId("95402").setBidId("95701").setTotal(new BigDecimal("50")))));
            when(evaluationRepo.selectById(95901L)).thenReturn(evaluation);

            TenderEvaluationScoreCmd cmd = scoreCmd(95901L, 95401L, 95701L);
            cmd.setPrice(new BigDecimal("80"));
            cmd.setTech(new BigDecimal("90"));
            cmd.setCommercial(new BigDecimal("70"));
            cmd.setDelivery(new BigDecimal("60"));
            // 加权总分 80.00，场均 (50+80)/2=65，|80-65|/65≈0.2308 > 0.15 → warn
            service.score(cmd);
            List<TenderScoreDeviation> deviations =
                    ProcurementJsonText.readList(evaluation.getDeviations(), TenderScoreDeviation[].class);
            assertEquals(1, deviations.size());
            assertEquals("95401", deviations.get(0).getExpertId());
            assertEquals("total", deviations.get(0).getField());
            assertEquals("warn", deviations.get(0).getLevel());
            assertEquals(new BigDecimal("0.231"), deviations.get(0).getDeviation());
        }
    }

    // ==================== ③ 出具报告 ====================

    @Test
    void 报告_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("评标记录不存在",
                    assertThrows(ServiceException.class, () -> service.report(null)).getMessage());

            FeTenderEvaluation evaluation = evaluationWithCommittee("scored", "[]");
            when(evaluationRepo.selectById(95901L)).thenReturn(evaluation);
            assertEquals("标段数据不完整",
                    assertThrows(ServiceException.class, () -> service.report(reportCmd(95901L))).getMessage());

            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L));
            when(bidRepo.selectByLotId(95101L)).thenReturn(List.of(new FeTenderBid().setId(95701L)));
            assertEquals("仍有评委未完成打分，不能出具报告",
                    assertThrows(ServiceException.class, () -> service.report(reportCmd(95901L))).getMessage());
        }
    }

    @Test
    void 报告_推荐文案与状态联动() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderEvaluation evaluation = evaluationWithCommittee("scored", "[]");
            evaluation.setScores(ProcurementJsonText.writeList(List.of(
                    new TenderEvalScore().setExpertId("95401").setBidId("95701").setTotal(new BigDecimal("80.00")))));
            when(evaluationRepo.selectById(95901L)).thenReturn(evaluation);
            FeTenderLot lot = new FeTenderLot().setId(95101L).setStatus("evaluating");
            when(lotRepo.selectById(95101L)).thenReturn(lot);
            when(bidRepo.selectByLotId(95101L)).thenReturn(
                    List.of(new FeTenderBid().setId(95701L).setSupplierId(501L)));
            when(supplierRepo.selectById(501L)).thenReturn(new FeTenderSupplier().setId(501L).setName("华东电气"));
            when(projectRepo.selectById(95001L)).thenReturn(new FeTenderProject().setId(95001L).setStatus("evaluating"));

            FeTenderEvaluation result = service.report(reportCmd(95901L));
            assertEquals("reported", result.getStatus());
            assertEquals("本标段共 1 份有效投标文件，评标委员会 1 人，推荐第 1 候选人：华东电气，得分 80.00。",
                    result.getReport());
            assertEquals("awarding", lot.getStatus());

            ArgumentCaptor<FeTenderProject> projectCaptor = ArgumentCaptor.forClass(FeTenderProject.class);
            verify(projectRepo).update(projectCaptor.capture());
            assertEquals("awarding", projectCaptor.getValue().getStatus());

            ArgumentCaptor<FeTenderAudit> auditCaptor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(auditCaptor.capture());
            assertEquals("buyer", auditCaptor.getValue().getRole());
            assertEquals("出具报告", auditCaptor.getValue().getAction());
        }
    }

    // ==================== 测试辅助 ====================

    private static FeTenderEvaluation evaluationWithCommittee(String status, String scores) {
        FeTenderEvaluation evaluation = new FeTenderEvaluation()
                .setId(95901L).setProjectId(95001L).setLotId(95101L)
                .setMethod("comprehensive").setWeights(ProcurementCalc.weightsOf("comprehensive"))
                .setStatus(status).setScores(scores).setDeviations("[]");
        evaluation.setCommittee(ProcurementJsonText.writeList(List.of(
                new TenderCommitteeMember().setExpertId("95401").setName("专家甲").setRole("chair"))));
        return evaluation;
    }

    private static TenderEvaluationScoreCmd scoreCmd(Long evaluationId, Long expertId, Long bidId) {
        TenderEvaluationScoreCmd cmd = new TenderEvaluationScoreCmd();
        cmd.setEvaluationId(evaluationId);
        cmd.setExpertId(expertId);
        cmd.setBidId(bidId);
        return cmd;
    }

    private static TenderEvaluationReportCmd reportCmd(Long evaluationId) {
        TenderEvaluationReportCmd cmd = new TenderEvaluationReportCmd();
        cmd.setEvaluationId(evaluationId);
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