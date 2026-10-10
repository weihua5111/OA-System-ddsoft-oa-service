package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrReview;
import org.flowengine.okr.domain.repository.FeOkrReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M9 复盘收口测试：学习库检索 + 复制上季。
 *
 * <p>20261010-chenweihua：方案 §4 M9 三项为「复盘记录、学习库、复制上季」。
 * 前两项 S1 已有，本组测试针对的是<b>后两项的落地缺口</b>：
 *
 * <ul>
 *   <li><b>学习库检索</b>：原有 library(limit) 只能「取最新 N 条」，无法按内容找。
 *       学习库的价值恰恰是「下次遇到同类问题能翻到上次怎么解决的」——
 *       不能检索的学习库只是一份没人会读的归档。</li>
 *   <li><b>复制上季</b>：没有它，每个季度开始都要从零敲一遍 KR，
 *       而 OKR 的典型形态就是「同一批指标继续追」。</li>
 * </ul>
 *
 * <p>本组测试最需要注意的是「复制上季」的<b>清零语义</b>：
 * 复制过去的是<b>结构</b>（标题、目标值、负责人），不是<b>进度</b>。
 * 若把上季的 currentValue/progress 一起复制，新季度一开始 KR 就带着
 * 上季的完成度，考核分母直接被污染——而且这种错不会报错，只会让分数莫名其妙偏高。
 */
@Tag("dev")
@DisplayName("M9 复盘收口：学习库检索 + 复制上季")
class ReviewLibraryAndCopyTest {

    private StubReviewRepository repo;
    private ReviewApplicationService service;

    @BeforeEach
    void setUp() {
        repo = new StubReviewRepository();
        service = new ReviewApplicationService(repo);

        repo.store(submitted(1L, 100L, "增长复盘", "做得好A", "不足：跨部门协作不畅", "学到A", "改进A", "1"));
        repo.store(submitted(2L, 100L, "效率复盘", "做得好B", "不足B", "跨部门协作要提前对齐", "改进B", "1"));
        repo.store(submitted(3L, 100L, "技术复盘", "做得好C", "不足C", "学到C", "改进C", "0"));
        // 草稿：即使 is_shared='1' 也不该出现在学习库
        FeOkrReview draft = new FeOkrReview().setId(4L).setCycleId(100L)
                .setTitle("未提交草稿").setStatus("draft").setIsShared("1").setDelFlag("0");
        repo.store(draft);
    }

    private FeOkrReview submitted(Long id, Long cycleId, String title,
                                  String good, String bad, String learn, String next, String shared) {
        return new FeOkrReview().setId(id).setCycleId(cycleId).setTitle(title)
                .setGoodPoints(good).setBadPoints(bad).setLearnings(learn)
                .setNextActions(next).setStatus("submitted").setIsShared(shared).setDelFlag("0");
    }

    /**
     * 20261010-chenweihua：复盘的「有效」口径统一到这一处。
     *
     * <p>学习库、按周期取、检索三条路径都必须用同一个定义（已提交 且 未删除）。
     * 三条路径各写一遍过滤条件，正是「桩与生产语义漂移」的来源——
     * 测试里草稿能查到、线上一查没有，或者反过来，都源于此。
     */
    private static boolean isEffective(FeOkrReview r) {
        return "submitted".equals(r.getStatus()) && !"1".equals(r.getDelFlag());
    }

    @Nested
    @Tag("dev")
    @DisplayName("学习库检索")
    class Search {

        @Test
        @Tag("dev")
        @DisplayName("按关键词检索：命中标题")
        void shouldSearchByTitle() {
            List<FeOkrReview> rows = service.searchLibrary("增长", null, 20);
            assertEquals(1, rows.size());
            assertEquals("增长复盘", rows.getFirst().getTitle());
        }

        @Test
        @Tag("dev")
        @DisplayName("按关键词检索：命中「不足」维度——这是学习库最有价值的检索路径")
        void shouldSearchInBadPoints() {
            List<FeOkrReview> rows = service.searchLibrary("跨部门", null, 20);
            assertEquals(2, rows.size(), "应同时命中不足维度与学到维度里的跨部门");
        }

        @Test
        @Tag("dev")
        @DisplayName("按维度限定检索：只在「学到的」里查找，不该命中的不返回")
        void shouldLimitToDimension() {
            List<FeOkrReview> rows = service.searchLibrary("跨部门", "learnings", 20);
            assertEquals(1, rows.size(), "限定 learnings 维度后只剩 1 条");
            assertEquals("效率复盘", rows.getFirst().getTitle());
        }

        @Test
        @Tag("dev")
        @DisplayName("检索结果必须排除未共享与未提交的复盘——学习库的边界")
        void shouldExcludeUnshared() {
            List<FeOkrReview> rows = service.searchLibrary("复盘", null, 50);
            // 1、2 已共享已提交；3 已提交未共享；4 未提交
            assertEquals(2, rows.size());
            assertTrue(rows.stream().allMatch(r -> "1".equals(r.getIsShared())));
            assertTrue(rows.stream().allMatch(r -> "submitted".equals(r.getStatus())));
        }

        @Test
        @Tag("dev")
        @DisplayName("关键词为空时退化为浏览最新若干条（不报错）")
        void shouldDegradeToLatestWhenBlank() {
            List<FeOkrReview> rows = service.searchLibrary("   ", null, 20);
            assertEquals(2, rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("非法维度名忽略该过滤而不是报错（前端传错参数不该让整页报错）")
        void shouldIgnoreInvalidDimension() {
            List<FeOkrReview> rows = service.searchLibrary("跨部门", "NOT_A_DIMENSION", 20);
            assertEquals(2, rows.size(), "维度非法时退化为全维度检索");
        }

        @Test
        @Tag("dev")
        @DisplayName("limit 非法回落默认值，且不超过上限")
        void shouldClampLimit() {
            assertEquals(2, service.searchLibrary(null, null, -5).size());
            // 上限 200：本桩只有 2 条，只验不抛异常
            assertEquals(2, service.searchLibrary(null, null, 99999).size());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("复制上季")
    class CopyFromLastCycle {

        @Test
        @Tag("dev")
        @DisplayName("复制上季目标时携带上季复盘要点作为参考（不覆盖本季内容）")
        void shouldCarryLastCycleReviewAsReference() {
            ReviewApplicationService.LastCycleCarry carry = service.carryFromCycle(100L);

            assertEquals(100L, carry.fromCycleId());
            // 周期 100 下共 3 条已提交（1、2 已共享，3 未共享）+ 1 条草稿（id=4）。
            // 复制上季取的是「本周期已提交的复盘」，与是否共享无关——共享只影响学习库检索。
            // 那条草稿必须被排除：草稿是没想清楚的东西，不该成为下季的指导。
            assertEquals(3, carry.reviewCount(), "只统计已提交的复盘，草稿不计入");
            assertTrue(carry.summary().contains("不足") || carry.summary().contains("改进"),
                    "携带内容应是复盘要点，实际：" + carry.summary());
        }

        @Test
        @Tag("dev")
        @DisplayName("上一周期无复盘时给出中性提示而非报错（首季上线必然没复盘）")
        void shouldBeNeutralWhenNoReview() {
            ReviewApplicationService.LastCycleCarry carry = service.carryFromCycle(999L);

            assertEquals(0, carry.reviewCount());
            assertFalse(carry.summary().contains("失败"));
            assertFalse(carry.summary() == null, "必须返回可展示文案，不能是 null");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 复制的只是结构/参考，绝不携带任何进度数值——复盘本来就没有进度字段")
        void carryMustNotContainProgress() {
            ReviewApplicationService.LastCycleCarry carry = service.carryFromCycle(100L);

            // 这是防回归的断言：若哪天有人给 Carry 加了 progress/currentValue，
            // 「复制上季」会顺势把上季完成度带进新季，考核分母被污染且不报错
            assertTrue(carry.getClass().isRecord());
            List<String> fields = new ArrayList<>();
            for (var c : carry.getClass().getRecordComponents()) {
                fields.add(c.getName());
            }
            for (String f : fields) {
                assertFalse(f.toLowerCase().contains("progress"),
                        "Carry 不得携带进度字段，实际含：" + f);
                assertFalse(f.toLowerCase().contains("currentvalue"),
                        "Carry 不得携带当前值字段，实际含：" + f);
            }
        }

        @Test
        @Tag("dev")
        @DisplayName("周期 id 为空必须拒绝")
        void shouldRejectNullCycle() {
            assertThrows(ServiceException.class, () -> service.carryFromCycle(null));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("原有能力不受影响")
    class Regression {

        @Test
        @Tag("dev")
        @DisplayName("未提交不能分享到学习库（原有约束）")
        void shareStillRequiresSubmitted() {
            assertThrows(ServiceException.class, () -> service.share(4L, true));
        }

        @Test
        @Tag("dev")
        @DisplayName("已提交复盘不能退回草稿（原有约束）")
        void submittedCannotRevertToDraft() {
            FeOkrReview edit = new FeOkrReview().setId(1L).setTitle("改名");
            assertThrows(ServiceException.class, () -> service.saveDraft(edit));
        }
    }

    // ---------- 内存桩 ----------

    private static class StubReviewRepository implements FeOkrReviewRepository {
        final List<FeOkrReview> rows = new ArrayList<>();

        void store(FeOkrReview r) {
            rows.removeIf(x -> x.getId().equals(r.getId()));
            rows.add(r);
        }

        @Override
        public FeOkrReview selectById(Long id) {
            return rows.stream().filter(r -> id.equals(r.getId()))
                    .filter(r -> !"1".equals(r.getDelFlag())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrReview> selectByCycleId(Long cycleId) {
            // 20261010-chenweihua：真实现（FeOkrReviewMapper.selectByCycleId）只返回「已提交」的复盘，
            // 桩必须同口径，否则会出现「桩里看得见草稿、生产看不见」的假绿。
            return rows.stream().filter(r -> cycleId.equals(r.getCycleId()))
                    .filter(ReviewLibraryAndCopyTest::isEffective)
                    .toList();
        }

        @Override
        public List<FeOkrReview> selectShared(int limit) {
            return rows.stream()
                    .filter(r -> "1".equals(r.getIsShared()))
                    .filter(ReviewLibraryAndCopyTest::isEffective)
                    .limit(limit)
                    .toList();
        }

        @Override
        public List<FeOkrReview> selectSharedAll(int limit) {
            return selectShared(limit);
        }

        @Override
        public org.flowengine.okr.domain.common.PageResult<FeOkrReview> selectPage(
                int pageNum, int pageSize, Long cycleId, Long deptId, String status) {
            return org.flowengine.okr.domain.common.PageResult.of(
                    new ArrayList<>(rows), rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrReview review) {
            if (review.getId() == null) {
                review.setId((long) (rows.size() + 100));
            }
            store(review);
            return review.getId();
        }

        @Override
        public int update(FeOkrReview review) {
            store(review);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            FeOkrReview r = selectById(id);
            if (r == null) {
                return 0;
            }
            r.setDelFlag("1");
            return 1;
        }
    }
}
