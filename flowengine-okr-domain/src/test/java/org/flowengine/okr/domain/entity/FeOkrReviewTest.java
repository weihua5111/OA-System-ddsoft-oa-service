package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 复盘实体的领域规则测试。
 *
 * <p>锁住四维必填顺序与文案、提交态不可退稿、分享前置、学习库检索的
 * 维度归一化与朴素包含口径。异常文案与搬迁前逐字一致。
 */
@Tag("dev")
class FeOkrReviewTest {

    private FeOkrReview review() {
        return new FeOkrReview().setTitle("Q1 复盘").setCycleId(1L)
                .setGoodPoints("交付准时").setBadPoints("跨部门协作不畅")
                .setLearnings("提前对齐接口").setNextActions("建立联调周会");
    }

    // ---------- requireTitle / requireCompleteDimensions ----------

    @Test
    void 标题为空拒绝且文案一致() {
        assertEquals("复盘标题不能为空",
                assertThrows(ServiceException.class, () -> review().setTitle("  ").requireTitle()).getMessage());
        assertDoesNotThrow(() -> review().requireTitle());
    }

    @Test
    void 四维必填按顺序拒绝且文案一致() {
        assertEquals("复盘必须填写「做得好」的内容",
                assertThrows(ServiceException.class,
                        () -> review().setGoodPoints(null).requireCompleteDimensions()).getMessage());
        assertEquals("复盘必须填写「不足」的内容",
                assertThrows(ServiceException.class,
                        () -> review().setBadPoints("").requireCompleteDimensions()).getMessage());
        assertEquals("复盘必须填写「学到的」内容",
                assertThrows(ServiceException.class,
                        () -> review().setLearnings("  ").requireCompleteDimensions()).getMessage());
        assertEquals("复盘必须填写「下季度改进动作」",
                assertThrows(ServiceException.class,
                        () -> review().setNextActions(null).requireCompleteDimensions()).getMessage());
        assertDoesNotThrow(() -> review().requireCompleteDimensions());
    }

    // ---------- 提交态与草稿 ----------

    @Test
    void 已提交不能退稿() {
        FeOkrReview r = review().setStatus("submitted");
        assertTrue(r.isSubmitted());
        assertEquals("复盘已提交，不能再改回草稿",
                assertThrows(ServiceException.class, r::requireNotSubmitted).getMessage());
        assertDoesNotThrow(() -> review().setStatus("draft").requireNotSubmitted());
    }

    @Test
    void 新建草稿缺省值() {
        FeOkrReview r = review();
        r.initForDraft();
        assertEquals("draft", r.getStatus());
        assertEquals("0", r.getIsShared());
        assertEquals("0", r.getDelFlag());
        assertNotNull(r.getCreateTime());
    }

    @Test
    void 内容编辑不碰状态与共享标记() {
        FeOkrReview exist = review().setStatus("draft").setIsShared("0");
        FeOkrReview patch = review().setTitle("新标题").setSummary("概览")
                .setObjectiveId(10L).setOwnerId(1001L).setDeptId(5L).setStatus("submitted");
        exist.applyContentFrom(patch);
        assertEquals("新标题", exist.getTitle());
        assertEquals("概览", exist.getSummary());
        assertEquals(10L, exist.getObjectiveId());
        assertEquals(1001L, exist.getOwnerId());
        assertEquals(5L, exist.getDeptId());
        assertEquals("draft", exist.getStatus(), "状态只能走提交入口");
        assertEquals("0", exist.getIsShared());
    }

    @Test
    void 提交缺省不入学习库且显式共享不被覆盖() {
        FeOkrReview r = review();
        r.markSubmitted();
        assertEquals("submitted", r.getStatus());
        assertEquals("0", r.getIsShared(), "分享是显式决策，不能由提交顺带完成");
        assertEquals("0", r.getDelFlag());
        assertNotNull(r.getCreateTime());

        FeOkrReview shared = review().setIsShared("1");
        shared.markSubmitted();
        assertEquals("1", shared.getIsShared());
    }

    @Test
    void 更新路径提交覆盖内容并落提交态() {
        FeOkrReview exist = review().setStatus("draft");
        FeOkrReview patch = review().setTitle("定稿标题").setIsShared("1");
        exist.applySubmitFrom(patch);
        assertEquals("定稿标题", exist.getTitle());
        assertEquals("submitted", exist.getStatus());
        assertEquals("1", exist.getIsShared());
    }

    // ---------- applyShare ----------

    @Test
    void 未提交不能分享但取消分享不受限() {
        FeOkrReview draft = review().setStatus("draft");
        assertEquals("复盘尚未提交，不能分享到学习库",
                assertThrows(ServiceException.class, () -> draft.applyShare(true)).getMessage());
        assertDoesNotThrow(() -> draft.applyShare(false));
        assertEquals("0", draft.getIsShared());

        FeOkrReview submitted = review().setStatus("submitted");
        submitted.applyShare(true);
        assertEquals("1", submitted.getIsShared());
        submitted.applyShare(false);
        assertEquals("0", submitted.getIsShared());
    }

    // ---------- 检索 ----------

    @Test
    void 维度归一化非法退化为全维度() {
        assertNull(FeOkrReview.normalizeDimension(null));
        assertNull(FeOkrReview.normalizeDimension("  "));
        assertNull(FeOkrReview.normalizeDimension("summary"), "概览不在维度白名单");
        assertEquals("badPoints", FeOkrReview.normalizeDimension("badPoints"));
        assertEquals("badPoints", FeOkrReview.normalizeDimension(" badPoints "), "trim 后命中");
    }

    @Test
    void 按维度取文本未知维度为空() {
        FeOkrReview r = review();
        assertEquals("Q1 复盘", r.textOfDimension("title"));
        assertEquals("跨部门协作不畅", r.textOfDimension("badPoints"));
        assertNull(r.textOfDimension("summary"));
    }

    @Test
    void 全维度检索含概览且朴素包含() {
        FeOkrReview r = review().setSummary("整体达成");
        assertTrue(r.matches("协作", null), "四维命中");
        assertTrue(r.matches("达成", null), "概览只在全维度检索时参与");
        assertFalse(r.matches("达成", "badPoints"), "限定维度不搜概览");
        assertTrue(r.matches("跨部门", "badPoints"));
        assertFalse(r.matches("不存在的词", null));
        assertDoesNotThrow(() -> new FeOkrReview().matches("任意", null), "空文本不 NPE");
    }
}