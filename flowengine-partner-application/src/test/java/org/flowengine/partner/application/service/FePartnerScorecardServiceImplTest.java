package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerScorecardCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardPublishCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardReviewCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardScoringCmd;
import org.flowengine.partner.application.service.impl.FePartnerScorecardServiceImpl;
import org.flowengine.partner.application.support.ScorecardCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerScorecard;
import org.flowengine.partner.domain.enums.PartnerScorecardDimensionEnum;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerScorecardRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 绩效记分卡应用服务契约口径测试（契约 05 卷 §5.3 / 附录 A.100.10，真源 demo/performance.ts）。
 * 20261116-chenweihua：钉住新建守卫序与缺省值、评分状态/权重/得分守卫、
 * 复核防自审与打回闭环、发布复核前置与等级文案、列表派生字段（总分/等级/环比/权重异常）、分页归一。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerScorecardServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private static final ObjectMapper JSON = new ObjectMapper();

    private final FakeScorecardRepository cardRepo = new FakeScorecardRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerScorecardServiceImpl service = new FePartnerScorecardServiceImpl(cardRepo, partnerRepo);

    // ==================== ① 新建记分卡 ====================

    @Test
    void 新建记分卡_守卫序与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("记分卡信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择评估伙伴",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerScorecardCmd())).getMessage());

            PartnerScorecardCmd cmd = createCmd(999999L, "2026-Q3");
            assertEquals("评估伙伴不存在于伙伴主档",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            cmd.setPartnerId(partnerId);
            cmd.setPeriod(" ");
            assertEquals("请填写评估周期",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setPeriod(" 2026-Q3 ");
            Long id = service.create(cmd);
            FePartnerScorecard e = cardRepo.selectById(id);
            assertEquals("scoring", e.getStatus(), "create 强制 scoring");
            assertEquals("2026-Q3", e.getPeriod(), "period trim");
            assertEquals(partnerId, e.getPartnerId());
            assertNull(e.getPrevPeriod(), "新建 prevPeriod 为空（§5.13）");
            assertNull(e.getScorer());
            assertNull(e.getScoredAt());
            assertNull(e.getReviewer());
            assertNull(e.getPublisher());
            assertEquals("[]", e.getLogs());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());

            Map<String, BigDecimal> weights = readMap(e.getWeights());
            assertEquals(0, ScorecardCalc.weightSum(weights).compareTo(BigDecimal.ONE), "默认权重合计 1");
            Map<String, BigDecimal> scores = readMap(e.getScores());
            Map<String, BigDecimal> prevScores = readMap(e.getPrevScores());
            for (PartnerScorecardDimensionEnum dim : PartnerScorecardDimensionEnum.values()) {
                assertEquals(0, scores.get(dim.getCode()).compareTo(BigDecimal.ZERO), "本期零分 " + dim.getCode());
                assertEquals(0, prevScores.get(dim.getCode()).compareTo(BigDecimal.ZERO), "上期零分 " + dim.getCode());
            }
        }
    }

    // ==================== ② 提交评分 ====================

    @Test
    void 提交评分_状态权重得分守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("记分卡 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.scoring(null)).getMessage());
            assertEquals("记分卡 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.scoring(new PartnerScorecardScoringCmd())).getMessage());
            assertEquals("记分卡不存在或已删除",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(999999L, scores90(), ScorecardCalc.defaultWeights(), ""))).getMessage());

            Long published = seedCard("published", "播种评分", "2026-11-01", scores90());
            assertEquals("当前状态「已发布」不可提交评分",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(published, scores90(), ScorecardCalc.defaultWeights(), ""))).getMessage());
            Long reviewing = seedCard("reviewing", "播种评分", null, scores90());
            assertEquals("当前状态「待复核」不可提交评分",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(reviewing, scores90(), ScorecardCalc.defaultWeights(), ""))).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            Long id = service.create(createCmd(partnerId, "2026-Q3"));

            assertEquals("权重合计必须等于 100%",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(id, scores90(),
                                    weightsOf("0.25", "0.25", "0.2", "0.15", "0.1"), ""))).getMessage());
            assertEquals("权重合计必须等于 100%",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(id, scores90(), null, ""))).getMessage());

            assertEquals("请填写有效的「质量」得分（0-100）",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(id, scoresOf(null, "90", "90", "90", "90"),
                                    ScorecardCalc.defaultWeights(), ""))).getMessage());
            assertEquals("请填写有效的「质量」得分（0-100）",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(id, scoresOf("-1", "90", "90", "90", "90"),
                                    ScorecardCalc.defaultWeights(), ""))).getMessage());
            assertEquals("请填写有效的「质量」得分（0-100）",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(id, scoresOf("101", "90", "90", "90", "90"),
                                    ScorecardCalc.defaultWeights(), ""))).getMessage());
            assertEquals("请填写有效的「交付」得分（0-100）",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(id, scoresOf("90", null, "90", "90", "90"),
                                    ScorecardCalc.defaultWeights(), ""))).getMessage());
            assertEquals("请填写有效的「合规」得分（0-100）",
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(id, scoresOf("90", "90", "90", "90", "100.5"),
                                    ScorecardCalc.defaultWeights(), ""))).getMessage());

            String msg = service.scoring(scoringCmd(id, scoresOf("100", "90", "90", "90", "90"),
                    ScorecardCalc.defaultWeights(), " 评分意见 "));
            assertEquals("评分已提交，记分卡进入待复核", msg);
            FePartnerScorecard e = cardRepo.selectById(id);
            assertEquals("reviewing", e.getStatus());
            assertEquals("测试员", e.getScorer(), "评分人取登录昵称");
            assertEquals(LocalDate.now().toString(), e.getScoredAt());
            assertEquals("评分意见", e.getScoreOpinion(), "意见 trim");
            assertTrue(e.getLogs().contains("提交评分"), "留痕追加");
            assertTrue(e.getLogs().contains("测试员"));
            assertEquals(2, e.getVersion());
            assertEquals(0, new BigDecimal("100").compareTo(readMap(e.getScores()).get("quality")), "边界 100 合法");

            Long conflictId = service.create(createCmd(partnerId, "2026-Q4"));
            cardRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.scoring(scoringCmd(conflictId, scores90(), ScorecardCalc.defaultWeights(), ""))).getMessage());
        }
    }

    // ==================== ③ 复核 ====================

    @Test
    void 复核_守卫序与打回闭环() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("记分卡 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.review(null)).getMessage());
            assertEquals("记分卡不存在或已删除",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(999999L, "秦复核", "意见", true))).getMessage());

            Long scoring = seedCard("scoring", "", null, ScorecardCalc.zeroScores());
            assertEquals("当前状态「评分中」不可提交复核",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(scoring, "秦复核", "意见", true))).getMessage());
            Long published = seedCard("published", "播种评分", "2026-11-01", scores90());
            assertEquals("当前状态「已发布」不可提交复核",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(published, "秦复核", "意见", true))).getMessage());

            Long id = seedCard("reviewing", "周评分", null, scores90());
            assertEquals("请填写复核人",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(id, " ", "意见", true))).getMessage());
            assertEquals("复核人不能与评分人相同（周评分），请换一位复核人",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(id, "周评分", "意见", true))).getMessage());
            assertEquals("请填写复核意见",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(id, "秦复核", " ", true))).getMessage());

            String rejectMsg = service.review(reviewCmd(id, "秦复核", "依据不足", null));
            assertEquals("复核未通过，已打回评分环节", rejectMsg, "approved 缺省按打回");
            FePartnerScorecard e = cardRepo.selectById(id);
            assertEquals("scoring", e.getStatus(), "打回回评分中");
            assertNull(e.getReviewer());
            assertNull(e.getReviewedAt());
            assertNull(e.getReviewOpinion());
            assertTrue(e.getLogs().contains("复核打回"));

            service.scoring(scoringCmd(id, scores90(), ScorecardCalc.defaultWeights(), "补充依据"));
            String okMsg = service.review(reviewCmd(id, "秦复核", "同意", true));
            assertEquals("复核通过，可继续发布记分卡", okMsg);
            e = cardRepo.selectById(id);
            assertEquals("reviewing", e.getStatus(), "复核通过仍停 reviewing");
            assertEquals("秦复核", e.getReviewer());
            assertEquals(LocalDate.now().toString(), e.getReviewedAt());
            assertEquals("同意", e.getReviewOpinion());
            assertTrue(e.getLogs().contains("复核通过"));

            Long conflictId = seedCard("reviewing", "周评分", null, scores90());
            cardRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(conflictId, "秦复核", "同意", true))).getMessage());
        }
    }

    // ==================== ④ 发布 ====================

    @Test
    void 发布_复核前置与等级文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("记分卡 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.publish(null)).getMessage());
            assertEquals("记分卡不存在或已删除",
                    assertThrows(ServiceException.class,
                            () -> service.publish(publishCmd(999999L, "何发布", "意见"))).getMessage());

            Long scoring = seedCard("scoring", "", null, ScorecardCalc.zeroScores());
            assertEquals("当前状态「评分中」不可发布",
                    assertThrows(ServiceException.class,
                            () -> service.publish(publishCmd(scoring, "何发布", "意见"))).getMessage());
            Long published = seedCard("published", "周评分", "2026-11-01", scores90());
            assertEquals("当前状态「已发布」不可发布",
                    assertThrows(ServiceException.class,
                            () -> service.publish(publishCmd(published, "何发布", "意见"))).getMessage());

            Long noReview = seedCard("reviewing", "周评分", null, scores90());
            assertEquals("发布前必须先完成复核，请先提交复核",
                    assertThrows(ServiceException.class,
                            () -> service.publish(publishCmd(noReview, "何发布", "意见"))).getMessage());

            Long id = seedCard("reviewing", "周评分", "2026-11-10", scores90());
            assertEquals("请填写发布人",
                    assertThrows(ServiceException.class,
                            () -> service.publish(publishCmd(id, " ", "意见"))).getMessage());
            assertEquals("请填写发布意见",
                    assertThrows(ServiceException.class,
                            () -> service.publish(publishCmd(id, "何发布", " "))).getMessage());

            String msg = service.publish(publishCmd(id, "何发布", "纳入优选"));
            assertEquals("记分卡已发布，绩效等级 A 优秀", msg, "90 分恰落 A 阈值");
            FePartnerScorecard e = cardRepo.selectById(id);
            assertEquals("published", e.getStatus());
            assertEquals("何发布", e.getPublisher());
            assertEquals(LocalDate.now().toString(), e.getPublishedAt());
            assertEquals("纳入优选", e.getPublishOpinion());
            assertTrue(e.getLogs().contains("发布记分卡"));

            Long lowId = seedCard("reviewing", "周评分", "2026-11-10", scoresOf("50", "50", "50", "50", "50"));
            assertEquals("记分卡已发布，绩效等级 E 不合格",
                    service.publish(publishCmd(lowId, "何发布", "限期整改")));

            Long conflictId = seedCard("reviewing", "周评分", "2026-11-10", scores90());
            cardRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.publish(publishCmd(conflictId, "何发布", "意见"))).getMessage());
        }
    }

    // ==================== ⑤ 列表派生 ====================

    @Test
    void 列表派生_总分等级环比与权重异常() {
        Long aId = seedCard("published", "周评分", "2026-11-01", scores90());
        Long flatId = seedCardFull("published", "周评分", "2026-11-01",
                ScorecardCalc.defaultWeights(), scores90(), scores90());
        Long badId = seedCardFull("scoring", "", null,
                weightsOf("0.25", "0.25", "0.2", "0.15", "0.1"), scores90(), ScorecardCalc.zeroScores());
        Long zeroId = seedCard("scoring", "", null, ScorecardCalc.zeroScores());
        Long bId = seedCard("published", "周评分", "2026-11-01", scoresOf("80", "80", "80", "80", "80"));

        PageResult<FePartnerScorecard> page = service.page(1, 10);
        assertEquals(5, page.getTotal());

        FePartnerScorecard a = find(page, aId);
        assertEquals(0, new BigDecimal("90.0").compareTo(a.getTotal()));
        assertEquals("A", a.getGrade(), "等级后端判");
        assertEquals("up", a.getTrend().getDirection(), "上期为 0，总分环比上升");
        assertEquals(0, new BigDecimal("90.0").compareTo(a.getTrend().getDelta()));
        assertTrue(a.getScored());
        assertNull(a.getWeightIssue());
        assertEquals(5, a.getDimTrends().size());
        assertEquals("up", a.getDimTrends().get("quality").getDirection());

        FePartnerScorecard flat = find(page, flatId);
        assertEquals("flat", flat.getTrend().getDirection(), "本期与上期一致持平");
        assertEquals(0, BigDecimal.ZERO.compareTo(flat.getTrend().getDelta()));

        FePartnerScorecard bad = find(page, badId);
        assertEquals("权重合计必须等于 100%", bad.getWeightIssue(), "权重异常说明");

        FePartnerScorecard zero = find(page, zeroId);
        assertFalse(zero.getScored(), "全 0 视为未评分");
        assertEquals("E", zero.getGrade());
        assertEquals(0, BigDecimal.ZERO.compareTo(zero.getTotal()));

        FePartnerScorecard b = find(page, bId);
        assertEquals("B", b.getGrade(), "80 分恰落 B 阈值");
    }

    // ==================== ⑥ 分页 ====================

    @Test
    void 分页_上限与缺省归一() {
        for (int i = 0; i < 3; i++) {
            seedCard("scoring", "", null, ScorecardCalc.zeroScores());
        }
        service.page(0, 0);
        assertEquals(1, cardRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, cardRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999);
        assertEquals(2, cardRepo.lastPageNum);
        assertEquals(500, cardRepo.lastPageSize, "pageSize 上限 500");
        PageResult<FePartnerScorecard> page = service.page(1, 2);
        assertEquals(3, page.getTotal());
        assertEquals(2, page.getRows().size());
    }

    // ==================== 测试辅助 ====================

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

    private static PartnerScorecardCmd createCmd(Long partnerId, String period) {
        PartnerScorecardCmd cmd = new PartnerScorecardCmd();
        cmd.setPartnerId(partnerId);
        cmd.setPeriod(period);
        return cmd;
    }

    private static PartnerScorecardScoringCmd scoringCmd(Long id, Map<String, BigDecimal> scores,
                                                         Map<String, BigDecimal> weights, String opinion) {
        PartnerScorecardScoringCmd cmd = new PartnerScorecardScoringCmd();
        cmd.setId(id);
        cmd.setScores(scores);
        cmd.setWeights(weights);
        cmd.setOpinion(opinion);
        return cmd;
    }

    private static PartnerScorecardReviewCmd reviewCmd(Long id, String reviewer, String opinion, Boolean approved) {
        PartnerScorecardReviewCmd cmd = new PartnerScorecardReviewCmd();
        cmd.setId(id);
        cmd.setReviewer(reviewer);
        cmd.setOpinion(opinion);
        cmd.setApproved(approved);
        return cmd;
    }

    private static PartnerScorecardPublishCmd publishCmd(Long id, String publisher, String opinion) {
        PartnerScorecardPublishCmd cmd = new PartnerScorecardPublishCmd();
        cmd.setId(id);
        cmd.setPublisher(publisher);
        cmd.setOpinion(opinion);
        return cmd;
    }

    private Long seedCard(String status, String scorer, String reviewedAt, Map<String, BigDecimal> scores) {
        return seedCardFull(status, scorer, reviewedAt, ScorecardCalc.defaultWeights(), scores, ScorecardCalc.zeroScores());
    }

    private Long seedCardFull(String status, String scorer, String reviewedAt,
                              Map<String, BigDecimal> weights, Map<String, BigDecimal> scores,
                              Map<String, BigDecimal> prevScores) {
        FePartnerScorecard e = new FePartnerScorecard();
        e.setPartnerId(1L);
        e.setPeriod("2026-Q3");
        e.setStatus(status);
        e.setWeights(JSON.writeValueAsString(weights));
        e.setScores(JSON.writeValueAsString(scores));
        e.setPrevScores(JSON.writeValueAsString(prevScores));
        e.setScorer(scorer);
        e.setReviewedAt(reviewedAt);
        e.setLogs("[]");
        e.setVersion(1);
        e.setDelFlag("0");
        return cardRepo.insert(e);
    }

    private static FePartnerScorecard find(PageResult<FePartnerScorecard> page, Long id) {
        return page.getRows().stream()
                .filter(c -> Objects.equals(c.getId(), id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("列表缺记分卡 " + id));
    }

    private static Map<String, BigDecimal> scores90() {
        return scoresOf("90", "90", "90", "90", "90");
    }

    private static Map<String, BigDecimal> scoresOf(String... values) {
        return mapOf(values);
    }

    private static Map<String, BigDecimal> weightsOf(String... values) {
        return mapOf(values);
    }

    private static Map<String, BigDecimal> mapOf(String... values) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        PartnerScorecardDimensionEnum[] dims = PartnerScorecardDimensionEnum.values();
        for (int i = 0; i < dims.length; i++) {
            map.put(dims[i].getCode(), values[i] == null ? null : new BigDecimal(values[i]));
        }
        return map;
    }

    private static Map<String, BigDecimal> readMap(String json) {
        return JSON.readValue(json, new TypeReference<Map<String, BigDecimal>>() {
        });
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeScorecardRepository implements FePartnerScorecardRepository {
        private final Map<Long, FePartnerScorecard> rows = new LinkedHashMap<>();
        private long idSeq = 2700L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        @Override
        public PageResult<FePartnerScorecard> selectPage(int pageNum, int pageSize) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerScorecard> alive = new ArrayList<>();
            for (FePartnerScorecard o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    alive.add(copy(o));
                }
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerScorecard selectById(Long id) {
            FePartnerScorecard o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerScorecard entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerScorecard entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerScorecard stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerScorecard next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerScorecard o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerScorecard copy(FePartnerScorecard s) {
            FePartnerScorecard d = new FePartnerScorecard();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setPeriod(s.getPeriod());
            d.setPrevPeriod(s.getPrevPeriod());
            d.setStatus(s.getStatus());
            d.setWeights(s.getWeights());
            d.setScores(s.getScores());
            d.setPrevScores(s.getPrevScores());
            d.setScorer(s.getScorer());
            d.setScoredAt(s.getScoredAt());
            d.setScoreOpinion(s.getScoreOpinion());
            d.setReviewer(s.getReviewer());
            d.setReviewedAt(s.getReviewedAt());
            d.setReviewOpinion(s.getReviewOpinion());
            d.setPublisher(s.getPublisher());
            d.setPublishedAt(s.getPublishedAt());
            d.setPublishOpinion(s.getPublishOpinion());
            d.setLogs(s.getLogs());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    /** 主档仓储 fake：记分卡 create 仅用 selectById 校验伙伴存在 */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        Long seed(Long ownerId, Long deptId, String status, String roles) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setStatus(status);
            p.setRoles(roles);
            p.setVersion(1);
            p.setDelFlag("0");
            rows.put(id, p);
            return id;
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            FePartner d = new FePartner();
            d.setId(stored.getId());
            d.setName(stored.getName());
            d.setOwnerId(stored.getOwnerId());
            d.setDeptId(stored.getDeptId());
            d.setStatus(stored.getStatus());
            d.setRoles(stored.getRoles());
            d.setVersion(stored.getVersion());
            d.setDelFlag(stored.getDelFlag());
            return d;
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("记分卡测试不做归属收敛");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("记分卡测试不改主档");
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("记分卡测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("记分卡测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("记分卡测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("记分卡测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("记分卡测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("记分卡测试不按归属查伙伴");
        }
    }
}
