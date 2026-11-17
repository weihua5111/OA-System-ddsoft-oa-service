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

import java.util.ArrayList;
import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.procurement.application.cmd.TenderExpertDrawCmd;
import org.flowengine.partner.procurement.application.service.impl.FeTenderExpertServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.view.DrawResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.model.TenderCommitteeMember;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderExpertRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 评标专家应用服务契约口径测试（契约 06 卷 §6.5.2 抽取专家，P5 四种拦截 + 可复现）。
 * 20261117-chenweihua：钉住抽取七连守卫序、种子洗牌可复现、回避剔除与回避人数文案、
 * 凑不满拦截时不累加 drawCount、disabled 不参与、首人 chair、drawBatch/drawSeed 口径。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderExpertServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FeTenderExpertRepository expertRepo = mock(FeTenderExpertRepository.class);
    private final FeTenderEvaluationRepository evaluationRepo = mock(FeTenderEvaluationRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final ProcurementAuditSupport auditSupport = new ProcurementAuditSupport(auditRepo, bidRepo);
    private final FeTenderExpertServiceImpl service = new FeTenderExpertServiceImpl(
            expertRepo, evaluationRepo, lotRepo, projectRepo, bidRepo, auditSupport);

    // ==================== ① 抽取守卫序 ====================

    @Test
    void 抽取_七连守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("标段不存在",
                    assertThrows(ServiceException.class, () -> service.draw(null)).getMessage());

            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setProjectId(95001L));
            assertEquals("评标委员会人数必须为单数",
                    assertThrows(ServiceException.class, () -> service.draw(drawCmd(95101L, 6, null))).getMessage());
            assertEquals("评标委员会人数不得少于 5 人",
                    assertThrows(ServiceException.class, () -> service.draw(drawCmd(95101L, 3, null))).getMessage());
            assertEquals("该标段尚未创建评标记录",
                    assertThrows(ServiceException.class, () -> service.draw(drawCmd(95101L, 5, null))).getMessage());

            FeTenderEvaluation formed = new FeTenderEvaluation().setLotId(95101L);
            formed.setCommittee(ProcurementJsonText.writeList(List.of(
                    new TenderCommitteeMember().setExpertId("95401"))));
            when(evaluationRepo.selectByLotId(95101L)).thenReturn(formed);
            assertEquals("该标段已组建评标委员会",
                    assertThrows(ServiceException.class, () -> service.draw(drawCmd(95101L, 5, null))).getMessage());

            when(evaluationRepo.selectByLotId(95101L)).thenReturn(emptyEvaluation(95101L));
            when(expertRepo.selectAll()).thenReturn(experts(4));
            assertEquals("专家库人数不足，无法抽取",
                    assertThrows(ServiceException.class, () -> service.draw(drawCmd(95101L, 5, null))).getMessage());
        }
    }

    // ==================== ② 抽取成功 ====================

    @Test
    void 抽取_委员会组建与状态联动() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            stubDrawBase(7);
            when(bidRepo.selectByLotId(95101L)).thenReturn(List.of(new FeTenderBid().setSupplierId(501L)));

            DrawResult result = service.draw(drawCmd(95101L, 5, null));
            FeTenderEvaluation evaluation = result.getEvaluation();
            assertEquals("committee_formed", evaluation.getStatus());
            assertEquals(20261115, evaluation.getDrawSeed());
            assertEquals("DR-95101-20261115", evaluation.getDrawBatch());
            assertEquals("已抽取 5 名专家", result.getMessage());

            List<TenderCommitteeMember> committee =
                    ProcurementJsonText.readList(evaluation.getCommittee(), TenderCommitteeMember[].class);
            assertEquals(5, committee.size());
            assertEquals("chair", committee.get(0).getRole());
            for (int i = 1; i < committee.size(); i++) {
                assertEquals("member", committee.get(i).getRole());
                assertFalse(committee.get(i).getAvoided());
            }
            verify(expertRepo, times(5)).update(any(FeTenderExpert.class));

            ArgumentCaptor<FeTenderLot> lotCaptor = ArgumentCaptor.forClass(FeTenderLot.class);
            verify(lotRepo).update(lotCaptor.capture());
            assertEquals("evaluating", lotCaptor.getValue().getStatus());
            ArgumentCaptor<FeTenderProject> projectCaptor = ArgumentCaptor.forClass(FeTenderProject.class);
            verify(projectRepo).update(projectCaptor.capture());
            assertEquals("evaluating", projectCaptor.getValue().getStatus());

            ArgumentCaptor<FeTenderAudit> auditCaptor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(auditCaptor.capture());
            assertEquals("success", auditCaptor.getValue().getResult());
            assertEquals("抽取专家", auditCaptor.getValue().getAction());
        }
    }

    @Test
    void 抽取_回避剔除与文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            List<FeTenderExpert> pool = stubDrawBase(7);
            pool.get(0).setAvoidHistory("[{\"supplierId\":\"501\",\"reason\":\"关联企业\"}]");
            when(bidRepo.selectByLotId(95101L)).thenReturn(List.of(new FeTenderBid().setSupplierId(501L)));

            DrawResult result = service.draw(drawCmd(95101L, 5, null));
            assertEquals("已抽取 5 名专家，回避 1 人", result.getMessage());
            List<TenderCommitteeMember> committee =
                    ProcurementJsonText.readList(result.getEvaluation().getCommittee(), TenderCommitteeMember[].class);
            assertTrue(committee.stream().noneMatch(m -> "95401".equals(m.getExpertId())), "命中回避专家不进委员会");
        }
    }

    @Test
    void 抽取_回避后不足不累加次数() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            List<FeTenderExpert> pool = stubDrawBase(6);
            pool.get(0).setAvoidHistory("[{\"supplierId\":\"501\",\"reason\":\"关联企业\"}]");
            pool.get(1).setAvoidHistory("[{\"supplierId\":\"501\",\"reason\":\"曾任职\"}]");
            when(bidRepo.selectByLotId(95101L)).thenReturn(List.of(new FeTenderBid().setSupplierId(501L)));

            assertEquals("按专业与回避规则仅能抽到 4 人，无法组成 5 人委员会",
                    assertThrows(ServiceException.class, () -> service.draw(drawCmd(95101L, 5, null))).getMessage());
            verify(expertRepo, never()).update(any(FeTenderExpert.class));
        }
    }

    @Test
    void 抽取_disabled不参与() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            List<FeTenderExpert> pool = stubDrawBase(5);
            List<FeTenderExpert> withDisabled = new ArrayList<>(pool);
            for (int i = 0; i < 3; i++) {
                withDisabled.add(new FeTenderExpert().setId(95490L + i).setName("停用专家").setStatus("disabled").setDrawCount(0));
            }
            when(expertRepo.selectAll()).thenReturn(withDisabled);

            DrawResult result = service.draw(drawCmd(95101L, 5, null));
            List<TenderCommitteeMember> committee =
                    ProcurementJsonText.readList(result.getEvaluation().getCommittee(), TenderCommitteeMember[].class);
            assertEquals(5, committee.size());
            assertTrue(committee.stream().noneMatch(m -> m.getExpertId().startsWith("9549")));
        }
    }

    @Test
    void 抽取_自定义种子与可复现() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            stubDrawBase(7);
            DrawResult custom = service.draw(drawCmd(95101L, 5, 42));
            assertEquals(42, custom.getEvaluation().getDrawSeed());
            assertEquals("DR-95101-42", custom.getEvaluation().getDrawBatch());

            // 同种子同专家库 → 委员会顺序一致（可复现）：用两个全新标段，避免复用已组建委员会的 95101
            when(lotRepo.selectById(95102L)).thenReturn(new FeTenderLot().setId(95102L).setProjectId(95001L));
            when(evaluationRepo.selectByLotId(95102L)).thenReturn(emptyEvaluation(95102L));
            when(lotRepo.selectById(95103L)).thenReturn(new FeTenderLot().setId(95103L).setProjectId(95001L));
            when(evaluationRepo.selectByLotId(95103L)).thenReturn(emptyEvaluation(95103L));
            DrawResult first = service.draw(drawCmd(95102L, 5, 7));
            DrawResult second = service.draw(drawCmd(95103L, 5, 7));
            List<TenderCommitteeMember> c1 =
                    ProcurementJsonText.readList(first.getEvaluation().getCommittee(), TenderCommitteeMember[].class);
            List<TenderCommitteeMember> c2 =
                    ProcurementJsonText.readList(second.getEvaluation().getCommittee(), TenderCommitteeMember[].class);
            assertEquals(c1.size(), c2.size());
            for (int i = 0; i < c1.size(); i++) {
                assertEquals(c1.get(i).getExpertId(), c2.get(i).getExpertId(), "同种子抽取顺序须一致");
            }
        }
    }

    // ==================== 测试辅助 ====================

    /** 布置抽取基础：标段 + 空评标 + 专家库 + 项目；返回专家库列表供测试追加回避/停用 */
    private List<FeTenderExpert> stubDrawBase(int expertCount) {
        when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setProjectId(95001L));
        when(evaluationRepo.selectByLotId(95101L)).thenReturn(emptyEvaluation(95101L));
        List<FeTenderExpert> pool = experts(expertCount);
        when(expertRepo.selectAll()).thenReturn(pool);
        when(projectRepo.selectById(95001L)).thenReturn(new FeTenderProject().setId(95001L));
        return pool;
    }

    private static FeTenderEvaluation emptyEvaluation(Long lotId) {
        FeTenderEvaluation evaluation = new FeTenderEvaluation().setLotId(lotId).setProjectId(95001L).setStatus("reviewing");
        evaluation.setCommittee("[]");
        evaluation.setScores("[]");
        evaluation.setDeviations("[]");
        return evaluation;
    }

    private static List<FeTenderExpert> experts(int count) {
        List<FeTenderExpert> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new FeTenderExpert().setId(95401L + i).setName("专家" + (i + 1))
                    .setOrg("某研究院").setMajor("机电").setStatus("active").setDrawCount(0).setAvoidHistory("[]"));
        }
        return list;
    }

    private static TenderExpertDrawCmd drawCmd(Long lotId, Integer count, Integer seed) {
        TenderExpertDrawCmd cmd = new TenderExpertDrawCmd();
        cmd.setLotId(lotId);
        cmd.setCount(count);
        cmd.setSeed(seed);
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