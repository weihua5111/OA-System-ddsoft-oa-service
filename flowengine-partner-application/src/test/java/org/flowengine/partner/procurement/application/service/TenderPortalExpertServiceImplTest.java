package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.impl.TenderPortalExpertServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementTodoSupport;
import org.flowengine.partner.procurement.application.view.BidOption;
import org.flowengine.partner.procurement.application.view.EvalOverview;
import org.flowengine.partner.procurement.application.view.ExpertAssignment;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 专家/评委工作台契约口径测试（契约 06 卷 §6.6）。
 * 20261117-chenweihua：钉住委员会成员身份过滤、非本人委员会 overview 返回 null / bidOptions 空（不泄露他人评审）、
 * 匿名编号「投标人 {bidId尾3位}」、权重文案百分比、主任委员/评委角色、回避提示、本人打分与偏离计数。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class TenderPortalExpertServiceImplTest {

    private static final String COMMITTEE =
            "[{\"expertId\":\"95401\",\"role\":\"chair\",\"avoided\":false},{\"expertId\":\"95402\",\"role\":\"member\"}]";

    private final FeTenderEvaluationRepository evaluationRepo = mock(FeTenderEvaluationRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final ProcurementTodoSupport todoSupport = mock(ProcurementTodoSupport.class);
    private final TenderPortalExpertServiceImpl service =
            new TenderPortalExpertServiceImpl(evaluationRepo, lotRepo, projectRepo, bidRepo, todoSupport);

    @Test
    void 任务列表_仅本人委员会_角色与计数() {
        when(evaluationRepo.selectAll()).thenReturn(List.of(
                eval(95901L, "reviewing", COMMITTEE)
                        .setScores("[{\"expertId\":\"95401\",\"bidId\":\"95701\",\"total\":85.00}]")
                        .setDeviations("[{\"expertId\":\"95401\",\"field\":\"total\",\"deviation\":0.09,\"level\":\"notice\"}]"),
                eval(95902L, "committee_formed",
                        "[{\"expertId\":\"95401\",\"role\":\"member\",\"avoided\":true}]").setScores("[]"),
                eval(95903L, "reviewing", "[{\"expertId\":\"95402\"}]")));
        when(projectRepo.selectAll()).thenReturn(List.of(
                new FeTenderProject().setId(95001L).setName("华东电气采购项目")));
        when(lotRepo.selectAll()).thenReturn(List.of(
                new FeTenderLot().setId(95101L).setTitle("标段一")));
        when(bidRepo.selectByLotId(95101L)).thenReturn(List.of(
                new FeTenderBid().setId(95701L), new FeTenderBid().setId(95702L)));
        PageResult<ExpertAssignment> page = service.assignments(1, 10, 95401L);
        assertEquals(2, page.getTotal());
        ExpertAssignment chair = page.getRows().get(0);
        assertEquals("95901", chair.getEvaluationId());
        assertEquals("主任委员", chair.getRole());
        assertEquals("综合评分法", chair.getMethod());
        assertEquals(1, chair.getScored());
        assertEquals(2, chair.getTotalBids());
        assertEquals(1, chair.getDeviations());
        assertEquals("", chair.getAvoidHint());
        assertEquals("华东电气采购项目", chair.getProjectName());
        assertEquals("标段一", chair.getLotTitle());
        ExpertAssignment avoided = page.getRows().get(1);
        assertEquals("评委", avoided.getRole());
        assertEquals("该标段存在与投标人关联，需回避", avoided.getAvoidHint());
        assertEquals(0, avoided.getScored());
        // 非本人委员会不可见
        assertEquals(0, service.assignments(1, 10, 95403L).getTotal());
        assertEquals(0, service.assignments(1, 10, null).getTotal());
    }

    @Test
    void 评审概览_非本人返回null_本人匿名裁剪() {
        when(evaluationRepo.selectById(95901L)).thenReturn(eval(95901L, "reviewing", COMMITTEE)
                .setScores("[{\"expertId\":\"95401\",\"bidId\":\"95701\",\"total\":85.00},"
                        + "{\"expertId\":\"95402\",\"bidId\":\"95701\",\"total\":80.00}]")
                .setReport("评标报告正文"));
        assertNull(service.overview(95901L, 95403L));
        assertNull(service.overview(null, 95401L));
        assertNull(service.overview(95901L, null));
        when(bidRepo.selectByLotId(95101L)).thenReturn(List.of(
                new FeTenderBid().setId(95701L), new FeTenderBid().setId(95702L)));
        EvalOverview overview = service.overview(95901L, 95401L);
        assertEquals("95901", overview.getEvaluationId());
        assertEquals(2, overview.getBidCount());
        assertEquals("综合评分法", overview.getMethod());
        // 权重缺省按评标办法：综合评分法 40/35/15/10
        assertEquals("价格 40% / 技术 35% / 商务 15% / 交期 10%", overview.getWeightsLabel());
        assertEquals(2, overview.getScoredCount());
        assertEquals(1, overview.getMyScores().size());
        assertEquals("投标人 701", overview.getMyScores().get(0).getBidLabel());
        assertEquals(0, new BigDecimal("85.00").compareTo(overview.getMyScores().get(0).getTotal()));
        assertEquals("评标报告正文", overview.getReport());
    }

    @Test
    void 评审概览_实体权重优先() {
        when(evaluationRepo.selectById(95901L)).thenReturn(eval(95901L, "reviewing", COMMITTEE)
                .setWeights(Map.of("price", new BigDecimal("0.6"), "tech", new BigDecimal("0.2"),
                        "commercial", new BigDecimal("0.1"), "delivery", new BigDecimal("0.1")))
                .setScores("[]"));
        when(bidRepo.selectByLotId(95101L)).thenReturn(List.of());
        EvalOverview overview = service.overview(95901L, 95401L);
        assertEquals("价格 60% / 技术 20% / 商务 10% / 交期 10%", overview.getWeightsLabel());
        assertEquals(0, overview.getBidCount());
        assertTrue(overview.getMyScores().isEmpty());
    }

    @Test
    void 投标选项_匿名编号_非本人空列表() {
        when(evaluationRepo.selectById(95901L)).thenReturn(eval(95901L, "reviewing", COMMITTEE));
        assertTrue(service.bidOptions(95901L, 95403L).isEmpty());
        assertTrue(service.bidOptions(null, 95401L).isEmpty());
        when(bidRepo.selectByLotId(95101L)).thenReturn(List.of(
                new FeTenderBid().setId(95701L), new FeTenderBid().setId(95702L)));
        List<BidOption> options = service.bidOptions(95901L, 95401L);
        assertEquals(2, options.size());
        assertEquals("投标人 701", options.get(0).getLabel());
        assertEquals("95701", options.get(0).getValue());
        assertEquals("投标人 702", options.get(1).getLabel());
        assertEquals("95702", options.get(1).getValue());
    }

    @Test
    void 待办_委托派生支撑() {
        when(todoSupport.expertTodos(95401L)).thenReturn(List.of(
                new PendingTodo().setId("td-exp-95901").setStatus("open")));
        PageResult<PendingTodo> page = service.todos(1, 10, 95401L);
        assertEquals(1, page.getTotal());
        assertEquals("td-exp-95901", page.getRows().get(0).getId());
    }

    private static FeTenderEvaluation eval(Long id, String status, String committee) {
        return new FeTenderEvaluation().setId(id).setProjectId(95001L).setLotId(95101L)
                .setStatus(status).setMethod("comprehensive").setCommittee(committee)
                .setScores("[]").setDeviations("[]").setReport("");
    }
}
