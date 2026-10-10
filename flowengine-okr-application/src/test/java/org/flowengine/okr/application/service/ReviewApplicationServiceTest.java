package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 复盘应用服务测试。
 *
 * <p>20261010-chenweihua：复盘的价值在「提交」这个动作——草稿只是个人笔记，
 * 提交后才进入学习库并对团队可见。因此测试重点是提交前的必填校验与状态流转。
 */
@Tag("dev")
@DisplayName("复盘应用服务")
class ReviewApplicationServiceTest {

    private StubReviewRepository repo;
    private ReviewApplicationService service;

    @BeforeEach
    void setUp() {
        repo = new StubReviewRepository();
        service = new ReviewApplicationService(repo);
    }

    private FeOkrReview draft() {
        return new FeOkrReview().setCycleId(100L).setTitle("2026Q1 OKR 复盘")
                .setGoodPoints("交付节奏稳定").setBadPoints("跨部门对齐偏晚")
                .setLearnings("需求澄清要前置").setNextActions("建立周对齐机制")
                .setOwnerId(1L).setDeptId(10L);
    }

    @Nested
    @Tag("dev")
    @DisplayName("保存草稿")
    class SaveDraft {

        @Test
        @Tag("dev")
        @DisplayName("保存草稿：状态为 draft，允许字段不全")
        void shouldSaveDraftWithPartialFields() {
            FeOkrReview r = new FeOkrReview().setCycleId(100L).setTitle("季度复盘");

            Long id = service.saveDraft(r);

            assertNotNull(id);
            assertEquals("draft", repo.rows.getFirst().getStatus());
        }

        @Test
        @Tag("dev")
        @DisplayName("草稿也必须有标题")
        void shouldRequireTitle() {
            FeOkrReview r = new FeOkrReview().setCycleId(100L).setTitle(" ");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.saveDraft(r));
            assertTrue(ex.getMessage().contains("标题"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("更新草稿：提交后不能再改回草稿")
        void shouldNotDowngradeSubmitted() {
            FeOkrReview r = draft();
            r.setStatus("submitted").setId(1L).setDelFlag("0");
            repo.store(r);

            r.setGoodPoints("改了");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.saveDraft(r));
            assertTrue(ex.getMessage().contains("已提交"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("提交复盘")
    class Submit {

        @Test
        @Tag("dev")
        @DisplayName("提交：四个维度齐全才允许提交")
        void shouldRequireAllFourDimensions() {
            FeOkrReview r = draft();
            r.setLearnings("  ");

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(r));
            assertTrue(ex.getMessage().contains("学到的"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("四维齐全提交成功，状态转 submitted")
        void shouldSubmitSuccessfully() {
            service.submit(draft());

            FeOkrReview saved = repo.rows.getFirst();
            assertEquals("submitted", saved.getStatus());
            assertNotNull(saved.getCreateTime());
        }

        @Test
        @Tag("dev")
        @DisplayName("分享到学习库：默认不分享，需显式指定")
        void shouldDefaultNotShared() {
            service.submit(draft());

            assertEquals("0", repo.rows.getFirst().getIsShared());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("学习库")
    class Library {

        @Test
        @Tag("dev")
        @DisplayName("学习库只返回已分享且已提交的复盘")
        void shouldOnlyReturnShared() {
            repo.store(new FeOkrReview().setId(1L).setStatus("submitted")
                    .setIsShared("1").setTitle("A").setDelFlag("0"));
            repo.store(new FeOkrReview().setId(2L).setStatus("submitted")
                    .setIsShared("0").setTitle("B").setDelFlag("0"));

            List<FeOkrReview> shared = service.library(10);

            assertEquals(1, shared.size());
            assertEquals("A", shared.getFirst().getTitle());
        }

        @Test
        @Tag("dev")
        @DisplayName("limit 非法时用默认值而不是抛异常（看板侧不应因参数问题挂掉）")
        void shouldFallbackLimit() {
            List<FeOkrReview> shared = service.library(-5);
            assertEquals(0, shared.size());
        }
    }

    // ---------- 内存桩 ----------

    private static class StubReviewRepository implements FeOkrReviewRepository {
        final List<FeOkrReview> rows = new ArrayList<>();

        void store(FeOkrReview r) {
            if (r.getId() == null) {
                r.setId((long) (rows.size() + 1000));
            }
            rows.add(r);
        }

        @Override
        public FeOkrReview selectById(Long id) {
            return rows.stream().filter(r -> id.equals(r.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrReview> selectByCycleId(Long cycleId) {
            return rows.stream().filter(r -> cycleId.equals(r.getCycleId())).toList();
        }

        @Override
        public List<FeOkrReview> selectShared(int limit) {
            return rows.stream()
                    .filter(r -> "submitted".equals(r.getStatus()) && "1".equals(r.getIsShared()))
                    .limit(Math.max(limit, 0))
                    .toList();
        }

        @Override
        public List<FeOkrReview> selectSharedAll(int limit) {
            return selectShared(limit);
        }

        @Override
        public PageResult<FeOkrReview> selectPage(int pageNum, int pageSize, Long cycleId,
                                                  Long deptId, String status) {
            return PageResult.of(rows, rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrReview review) {
            if (review.getId() == null) {
                review.setId((long) (rows.size() + 1000));
            }
            rows.add(review);
            return review.getId();
        }

        @Override
        public int update(FeOkrReview review) {
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).getId().equals(review.getId())) {
                    rows.set(i, review);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return rows.removeIf(r -> id.equals(r.getId())) ? 1 : 0;
        }
    }
}
