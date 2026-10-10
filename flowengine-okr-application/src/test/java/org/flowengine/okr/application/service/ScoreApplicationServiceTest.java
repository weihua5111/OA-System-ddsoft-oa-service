package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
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
    private ScoreApplicationService service;

    @BeforeEach
    void setUp() {
        scoreRepo = new StubScoreRepository();
        krRepo = new StubKeyResultRepository();
        service = new ScoreApplicationService(scoreRepo, krRepo);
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
