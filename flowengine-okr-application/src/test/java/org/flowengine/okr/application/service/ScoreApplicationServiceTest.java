package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrScore;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrScoreRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 评分应用服务测试。
 *
 * <p>20261010-chenweihua：评分直接决定考核结果，本测试覆盖三条最容易出事的分支：
 * ①零基线不得出分（否则 0→0 会被算成满分）；②两阶段评分（建议分 vs 定稿分）；
 * ③锁定后不可再改（锁定是终态，代表考核已归档）。
 */
@Tag("dev")
@DisplayName("评分应用服务")
class ScoreApplicationServiceTest {

    private StubScoreRepository scoreRepo;
    private StubKeyResultRepository krRepo;
    private OkrTestChangeRecorder changeTrace;
    private ScoreApplicationService service;

    @BeforeEach
    void setUp() {
        scoreRepo = new StubScoreRepository();
        krRepo = new StubKeyResultRepository();
        changeTrace = new OkrTestChangeRecorder();
        // 20261010-chenweihua：本类测评分算法（零基线、两阶段、锁定终态），
        // 数据权限自身由 ScoreDataScopeTest 覆盖；这里用 ALL 档位避免干扰。
        service = new ScoreApplicationService(scoreRepo, krRepo, Scopes.permissive(),
                changeTrace.recorder());
    }

    private FeOkrKeyResult kr(String start, String target, String current) {
        FeOkrKeyResult k = new FeOkrKeyResult().setId(200L)
                .setObjectiveId(300L).setCycleId(100L).setOwnerId(1L)
                .setMetricType("numeric").setDirection("increase")
                .setStartValue(new BigDecimal(start))
                .setTargetValue(new BigDecimal(target))
                .setCurrentValue(new BigDecimal(current))
                .setDelFlag("0");
        krRepo.store(k);
        return k;
    }

    @Nested
    @Tag("dev")
    @DisplayName("引擎算分")
    class Suggest {

        @Test
        @Tag("dev")
        @DisplayName("正常情形：(80-0)/(100-0) = 0.8，档位 excellent")
        void shouldComputeSuggestScore() {
            kr("0", "100", "80");

            FeOkrScore score = service.computeSuggest(200L);

            assertEquals(0, new BigDecimal("0.80").compareTo(score.getSuggestScore()));
            assertEquals("excellent", score.getScoreLevel());
            // 定稿分此时必须为空——引擎不能替人定稿
            assertNull(score.getFinalScore());
        }

        @Test
        @Tag("dev")
        @DisplayName("零基线不得出分：start=0 且 target=0 时 suggestScore 为空")
        void shouldNotScoreZeroBaseline() {
            kr("0", "0", "0");

            FeOkrScore score = service.computeSuggest(200L);

            // 这是本测试最关键的一条：不给分而不是给 1（满分）
            assertNull(score.getSuggestScore());
            assertNotNull(score.getScoreBasis(), "快照仍要留存，便于事后核查为何无分");
        }

        @Test
        @Tag("dev")
        @DisplayName("未打卡（currentValue 为空）不得出分")
        void shouldNotScoreWithoutCheckin() {
            FeOkrKeyResult k = new FeOkrKeyResult().setId(200L)
                    .setObjectiveId(300L).setCycleId(100L).setOwnerId(1L)
                    .setMetricType("numeric").setDirection("increase")
                    .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                    .setDelFlag("0");
            krRepo.store(k);

            FeOkrScore score = service.computeSuggest(200L);

            assertNull(score.getSuggestScore());
        }

        @Test
        @Tag("dev")
        @DisplayName("逆向指标：start=100 target=0 current=25，达成 0.75")
        void shouldScoreDecreaseDirection() {
            FeOkrKeyResult k = new FeOkrKeyResult().setId(200L)
                    .setObjectiveId(300L).setCycleId(100L).setOwnerId(1L)
                    .setMetricType("numeric").setDirection("decrease")
                    .setStartValue(new BigDecimal("100")).setTargetValue(BigDecimal.ZERO)
                    .setCurrentValue(new BigDecimal("25"))
                    .setDelFlag("0");
            krRepo.store(k);

            FeOkrScore score = service.computeSuggest(200L);

            assertEquals(0, new BigDecimal("0.75").compareTo(score.getSuggestScore()));
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 不存在必须拒绝")
        void shouldRejectMissingKr() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.computeSuggest(999L));
            assertTrue(ex.getMessage().contains("关键结果"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("人工定稿")
    class Finalize {

        @Test
        @Tag("dev")
        @DisplayName("定稿：finalScore 与 suggestScore 并存，改分原因必填")
        void shouldKeepBothScores() {
            kr("0", "100", "80");
            FeOkrScore suggest = service.computeSuggest(200L);
            scoreRepo.store(suggest);

            service.finalizeScore(suggest.getId(), new BigDecimal("0.90"), "考虑超额完成部分", 9L);

            FeOkrScore saved = scoreRepo.rows.getFirst();
            // 两个分都要在：这正是两阶段评分存在的意义
            assertEquals(0, new BigDecimal("0.80").compareTo(saved.getSuggestScore()));
            assertEquals(0, new BigDecimal("0.90").compareTo(saved.getFinalScore()));
            assertEquals("excellent", saved.getScoreLevel());
            assertEquals(9L, saved.getScorerId());
        }

        @Test
        @Tag("dev")
        @DisplayName("定稿分超出 0-1 必须拒绝")
        void shouldRejectOutOfRange() {
            kr("0", "100", "80");
            FeOkrScore suggest = service.computeSuggest(200L);
            scoreRepo.store(suggest);

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.finalizeScore(suggest.getId(), new BigDecimal("1.5"), "理由", 9L));
            assertTrue(ex.getMessage().contains("0 到 1") || ex.getMessage().contains("范围"),
                    "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("改分与原建议不一致时必须说明原因")
        void shouldRequireReasonWhenAdjusted() {
            kr("0", "100", "80");
            FeOkrScore suggest = service.computeSuggest(200L);
            scoreRepo.store(suggest);

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.finalizeScore(suggest.getId(), new BigDecimal("0.95"), "  ", 9L));
            assertTrue(ex.getMessage().contains("原因"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("未出分时不允许定稿（避免把零基线硬定成某个分）")
        void shouldRejectFinalizeWithoutSuggest() {
            kr("0", "0", "0");
            FeOkrScore suggest = service.computeSuggest(200L);
            scoreRepo.store(suggest);

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.finalizeScore(suggest.getId(), new BigDecimal("0.5"), "理由", 9L));
            assertTrue(ex.getMessage().contains("建议分"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("锁定")
    class Lock {

        @Test
        @Tag("dev")
        @DisplayName("锁定后不能再改分")
        void shouldRejectUpdateAfterLock() {
            kr("0", "100", "80");
            FeOkrScore suggest = service.computeSuggest(200L);
            suggest.setFinalScore(new BigDecimal("0.8"));
            scoreRepo.store(suggest);

            service.lock(suggest.getId(), 9L);

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.finalizeScore(suggest.getId(), new BigDecimal("0.9"), "理由", 9L));
            assertTrue(ex.getMessage().contains("锁定"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("锁定需记录锁定人与时间")
        void shouldRecordLockMeta() {
            kr("0", "100", "80");
            FeOkrScore suggest = service.computeSuggest(200L);
            suggest.setFinalScore(new BigDecimal("0.8"));
            scoreRepo.store(suggest);

            service.lock(suggest.getId(), 9L);

            FeOkrScore saved = scoreRepo.rows.getFirst();
            assertEquals("1", saved.getLockedFlag());
            assertNotNull(saved.getLockTime());
        }
    }

    /**
     * 周期评分表（方案 §4 M6「权重汇总、评分表导出」）。
     *
     * <p>20261010-chenweihua：单 KR 的评分早已实现，但<b>周期级聚合一直没有</b>——
     * 而考核真正要的是「这个季度、这个部门、这个目标，最后算出来多少分」。
     * 缺了这一层，评分表只能一行行看，无法回答任何汇总问题。
     *
     * <p>三条口径必须钉死，否则汇总分数会因为实现方式不同而漂移：
     * <ol>
     *   <li><b>未定稿的用建议分</b>：评分中周期里大量 KR 只有 suggestScore，
     *       若一律当 0 会把「还没评分」误算成「得了 0 分」；</li>
     *   <li><b>权重取自 KR</b>：口径与 ObjectiveApplicationService 的进度加权一致；</li>
     *   <li><b>未出分的 KR 整条剔除</b>，不参与加权、也不拉低分母（0 基线 KR 就是这种）。</li>
     * </ol>
     */
    @Nested
    @Tag("dev")
    @DisplayName("周期评分表汇总")
    class CycleRollup {

        private FeOkrKeyResult krWithWeight(Long id, String weight) {
            FeOkrKeyResult k = new FeOkrKeyResult().setId(id)
                    .setObjectiveId(300L).setCycleId(100L).setOwnerId(1L)
                    .setMetricType("numeric").setDirection("increase")
                    .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                    .setCurrentValue(BigDecimal.ZERO)
                    .setWeight(weight == null ? null : new BigDecimal(weight))
                    .setDelFlag("0");
            krRepo.store(k);
            return k;
        }

        private void score(Long krId, String suggest, String fin) {
            FeOkrScore s = new FeOkrScore().setId(krId * 10).setCycleId(100L)
                    .setObjectiveId(300L).setKeyResultId(krId).setTargetType("key_result")
                    .setSuggestScore(suggest == null ? null : new BigDecimal(suggest))
                    .setFinalScore(fin == null ? null : new BigDecimal(fin))
                    .setLockedFlag("0").setDelFlag("0");
            scoreRepo.store(s);
        }

        @Test
        @Tag("dev")
        @DisplayName("全部定稿：按 KR 权重加权平均（各行贡献之和 = 周期总分）")
        void shouldWeightedAverageWhenAllFinalized() {
            krWithWeight(200L, "50"); score(200L, "0.8", "0.8");
            krWithWeight(201L, "50"); score(201L, "0.4", "0.4");

            List<ScoreApplicationService.CycleScoreRow> rows = service.scoreSheet(100L);

            assertEquals(2, rows.size());
            BigDecimal total = rows.stream().map(ScoreApplicationService.CycleScoreRow::weightedScore)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, new BigDecimal("0.6").compareTo(total),
                    "加权应为 (0.8*0.5 + 0.4*0.5) = 0.6，实际：" + total);
        }

        @Test
        @Tag("dev")
        @DisplayName("未定稿的 KR 用建议分参与汇总，不当作 0 分")
        void shouldFallBackToSuggestWhenNotFinalized() {
            krWithWeight(200L, "100"); score(200L, "0.9", null);

            ScoreApplicationService.CycleScoreRow r = service.scoreSheet(100L).get(0);

            assertFalse(r.finalized(), "未定稿应标记 finalized=false");
            assertEquals(0, new BigDecimal("0.9").compareTo(r.effectiveScore()),
                    "未定稿时应取建议分 0.9，而不是 0");
        }

        @Test
        @Tag("dev")
        @DisplayName("未出分的 KR（0 基线）整条剔除，不拉低加权分数")
        void shouldExcludeUnscoredKeyResult() {
            krWithWeight(200L, "50"); score(200L, "1.0", "1.0");
            krWithWeight(201L, "50"); score(201L, null, null);   // 0 基线，无分

            List<ScoreApplicationService.CycleScoreRow> rows = service.scoreSheet(100L);

            assertEquals(1, rows.size(), "未出分的 KR 应被剔除，实际剩 " + rows.size() + " 条");
            assertEquals(0, BigDecimal.ONE.compareTo(rows.get(0).weightedScore()),
                    "只剩已出分的 1.0（占比 1），不应被无分的拉成 0.5，实际："
                            + rows.get(0).weightedScore());
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 无权重时按等权 1 处理，不因 weight 为空整条丢掉")
        void shouldTreatNullWeightAsOne() {
            krWithWeight(200L, null); score(200L, "0.6", "0.6");
            krWithWeight(201L, null); score(201L, "0.4", "0.4");

            List<ScoreApplicationService.CycleScoreRow> rows = service.scoreSheet(100L);

            assertEquals(2, rows.size(), "weight 为空不应导致行被丢弃");
            // weightedScore 是「该行对周期总分的贡献」，各行之和 = 周期总分
            BigDecimal total = rows.stream().map(ScoreApplicationService.CycleScoreRow::weightedScore)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, new BigDecimal("0.5").compareTo(total),
                    "等权两行加权总分应为 (0.6+0.4)/2 = 0.5，实际：" + total);
            // 降序排列，首行是 0.6 的那条，其贡献为 0.6×0.5 = 0.3
            assertEquals(0, new BigDecimal("0.3").compareTo(rows.get(0).weightedScore()),
                    "首行贡献应为 0.3，实际：" + rows.get(0).weightedScore());
        }

        @Test
        @Tag("dev")
        @DisplayName("按目标分组汇总：同一目标下多个 KR 合成一条目标分")
        void shouldGroupByObjective() {
            krWithWeight(200L, "50"); score(200L, "1.0", "1.0");
            krWithWeight(201L, "50"); score(201L, "0.5", "0.5");

            Map<Long, BigDecimal> byObjective = service.objectiveScoreSummary(100L);

            assertEquals(1, byObjective.size());
            assertEquals(0, new BigDecimal("0.75").compareTo(byObjective.get(300L)),
                    "目标 300 下 KR 平均应为 0.75");
        }

        @Test
        @Tag("dev")
        @DisplayName("周期无任何评分 → 返回空表而非抛错")
        void shouldReturnEmptyWhenNoScore() {
            assertTrue(service.scoreSheet(100L).isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("全部 KR 权重为 0 → 退化为等权，不得除零崩溃")
        void shouldFallbackToEqualWeightWhenAllZero() {
            // DDL 里 fe_okr_key_result.weight 是 NOT NULL DEFAULT 0，
            // 所以「周期内所有 KR 权重都是 0」是真实可达的数据状态
            krWithWeight(200L, "0"); score(200L, "0.8", "0.8");
            krWithWeight(201L, "0"); score(201L, "0.2", "0.2");

            List<ScoreApplicationService.CycleScoreRow> rows = service.scoreSheet(100L);

            assertEquals(2, rows.size());
            BigDecimal total = rows.stream().map(ScoreApplicationService.CycleScoreRow::weightedScore)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, new BigDecimal("0.5").compareTo(total),
                    "权重全为 0 时应退化为等权平均 (0.8+0.2)/2 = 0.5，实际：" + total);
        }

        @Test
        @Tag("dev")
        @DisplayName("部分 KR 权重为 0 → 该 KR 不计入汇总（0 权重即 0 贡献）")
        void shouldTreatZeroWeightAsNoContribution() {
            krWithWeight(200L, "100"); score(200L, "0.9", "0.9");
            krWithWeight(201L, "0"); score(201L, "0.1", "0.1");

            BigDecimal total = service.scoreSheet(100L).stream()
                    .map(ScoreApplicationService.CycleScoreRow::weightedScore)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            assertEquals(0, new BigDecimal("0.9").compareTo(total),
                    "只有 0.9 那条有权重，总分应为 0.9，实际：" + total);
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("自动留痕（M6 改分留因 + M7）")
    class ChangeTrace {

        @Test
        @Tag("dev")
        @DisplayName("首次计算建议分留 create 一行")
        void firstComputeTracedAsCreate() {
            kr("0", "100", "80");

            Long id = service.saveSuggest(200L);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("score", id);
            assertEquals(1, rows.size());
            assertEquals("create", rows.getFirst().getAction());
            assertEquals("引擎计算建议分", rows.getFirst().getChangeReason());
            assertEquals(100L, rows.getFirst().getCycleId().longValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("重算建议分留 update 行，且不重复插一条：一个 KR 只能有一条有效评分")
        void recomputeTracedAsUpdate() {
            kr("0", "100", "80");
            Long id = service.saveSuggest(200L);
            changeTrace.clear();

            krRepo.byId.get(200L).setCurrentValue(new BigDecimal("100"));
            Long sameId = service.saveSuggest(200L);

            assertEquals(id, sameId);
            assertEquals(1, scoreRepo.rows.size(), "重算必须走更新而不是再插一条");
            assertTrue(changeTrace.fields("score", id).contains("suggestScore"),
                    "实际留痕字段：" + changeTrace.fields("score", id));
            assertEquals("重新计算引擎建议分", changeTrace.rowsFor("score", id).getFirst().getChangeReason());
        }

        @Test
        @Tag("dev")
        @DisplayName("定稿留一行 finalScore，原因取改分原因")
        void finalizeTracedWithAdjustReason() {
            kr("0", "100", "80");
            Long id = service.saveSuggest(200L);
            changeTrace.clear();

            service.finalizeScore(id, new BigDecimal("0.90"), "考虑超额完成部分", 9L);

            FeOkrChangeLog row = changeTrace.rowsFor("score", id).getFirst();
            assertEquals("update", row.getAction());
            assertEquals("finalScore", row.getFieldName());
            assertEquals("考虑超额完成部分", row.getChangeReason());
            assertEquals("0.90", row.getAfterValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("改两次分留两行：评分列上的原因会被下一次覆盖，历史只能靠留痕")
        void everyAdjustmentKeepsItsOwnRow() {
            kr("0", "100", "80");
            Long id = service.saveSuggest(200L);
            changeTrace.clear();

            service.finalizeScore(id, new BigDecimal("0.90"), "第一次：超额完成", 9L);
            service.finalizeScore(id, new BigDecimal("0.70"), "第二次：复核后下调", 9L);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("score", id);
            assertEquals(2, rows.size());
            assertEquals("第一次：超额完成", rows.get(0).getChangeReason());
            assertEquals("第二次：复核后下调", rows.get(1).getChangeReason());
            assertEquals("0.90", rows.get(0).getAfterValue());
            assertEquals("0.90", rows.get(1).getBeforeValue(), "第二行的前值必须接上第一行的后值");
            // 评分行自身只剩最后一次的 adjustReason——这正是必须留痕的理由
            assertEquals("第二次：复核后下调", scoreRepo.rows.getFirst().getAdjustReason());
        }

        @Test
        @Tag("dev")
        @DisplayName("定稿分与建议分一致时原因写「人工定稿」，不留空")
        void finalizeEqualSuggestStillHasReason() {
            kr("0", "100", "80");
            Long id = service.saveSuggest(200L);
            changeTrace.clear();

            service.finalizeScore(id, new BigDecimal("0.80"), null, 9L);

            assertEquals("人工定稿（与建议分一致）", changeTrace.rowsFor("score", id).getFirst().getChangeReason());
        }

        @Test
        @Tag("dev")
        @DisplayName("锁定留 lock 一行：动作要和「有人改了分」区分开")
        void lockTracedAsLockAction() {
            kr("0", "100", "80");
            Long id = service.saveSuggest(200L);
            service.finalizeScore(id, new BigDecimal("0.80"), null, 9L);
            changeTrace.clear();

            service.lock(id, 9L);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("score", id);
            assertEquals(1, rows.size());
            assertEquals("lock", rows.getFirst().getAction());
            assertEquals("\"1\"", rows.getFirst().getAfterValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("被锁定拦下的重算不留痕")
        void rejectedRecomputeLeavesNoTrace() {
            kr("0", "100", "80");
            Long id = service.saveSuggest(200L);
            service.finalizeScore(id, new BigDecimal("0.80"), null, 9L);
            service.lock(id, 9L);
            changeTrace.clear();

            assertThrows(ServiceException.class, () -> service.saveSuggest(200L));

            assertEquals(0, changeTrace.rowsFor("score", id).size());
        }
    }

    // ---------- 内存桩 ----------

    private static class StubScoreRepository implements FeOkrScoreRepository {
        final List<FeOkrScore> rows = new ArrayList<>();

        void store(FeOkrScore s) {
            if (s.getId() == null) {
                s.setId((long) (rows.size() + 1000));
            }
            rows.add(s);
        }

        @Override
        public FeOkrScore selectById(Long id) {
            return rows.stream().filter(r -> id.equals(r.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrScore> selectByCycleId(Long cycleId) {
            return rows.stream().filter(r -> cycleId.equals(r.getCycleId())).toList();
        }

        @Override
        public FeOkrScore selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(r -> keyResultId.equals(r.getKeyResultId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrScore> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(r -> keyResultIds.contains(r.getKeyResultId())).toList();
        }

        @Override
        public PageResult<FeOkrScore> selectPage(int pageNum, int pageSize, Long cycleId,
                                                  String targetType, Long deptId) {
            return PageResult.of(rows, rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrScore score) {
            if (score.getId() == null) {
                score.setId((long) (rows.size() + 1000));
            }
            rows.add(score);
            return score.getId();
        }

        @Override
        public int update(FeOkrScore score) {
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).getId().equals(score.getId())) {
                    rows.set(i, score);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return rows.removeIf(r -> id.equals(r.getId())) ? 1 : 0;
        }

        @Override
        public int deleteByKeyResultId(Long keyResultId) {
            return rows.removeIf(r -> keyResultId.equals(r.getKeyResultId())) ? 1 : 0;
        }
    }

    private static class StubKeyResultRepository implements FeOkrKeyResultRepository {
        final Map<Long, FeOkrKeyResult> byId = new HashMap<>();

        void store(FeOkrKeyResult kr) {
            byId.put(kr.getId(), kr);
        }

        @Override
        public FeOkrKeyResult selectById(Long id) {
            return byId.get(id);
        }

        @Override
        public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
            return byId.values().stream().filter(k -> ids.contains(k.getId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return byId.values().stream().filter(k -> objectiveId.equals(k.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> objectiveIds) {
            return byId.values().stream().filter(k -> objectiveIds.contains(k.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return byId.values().stream().filter(k -> cycleId.equals(k.getCycleId())).toList();
        }

        @Override
        public PageResult<FeOkrKeyResult> selectPage(int pageNum, int pageSize, Long cycleId, Long objectiveId,
                                                      Long ownerId, String status, String keyword) {
            return PageResult.of(new ArrayList<>(byId.values()), byId.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrKeyResult keyResult) {
            byId.put(keyResult.getId(), keyResult);
            return keyResult.getId();
        }

        @Override
        public int update(FeOkrKeyResult keyResult) {
            byId.put(keyResult.getId(), keyResult);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return byId.remove(id) != null ? 1 : 0;
        }

        @Override
        public long countByObjectiveId(Long objectiveId) {
            return byId.values().stream().filter(k -> objectiveId.equals(k.getObjectiveId())).count();
        }
    }
}
