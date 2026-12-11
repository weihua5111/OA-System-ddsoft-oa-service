package org.flowengine.domain.model.form.aggregate;

import org.flowengine.domain.model.form.value.FormStatus;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 表单设计聚合根规则测试（form-domain 首批测试）。
 *
 * <p>发布/下线准入文案逐字、状态 null 与未知码回落草稿、版本只升不降、
 * 最新版本缺省、市场五属性一起写。
 */
@Tag("dev")
class FormDesignTest {

    private FormDesign withStatus(Integer status) {
        FormDesign form = new FormDesign();
        form.setStatus(status);
        return form;
    }

    // ==================== requirePublishable ====================

    @Test
    void 发布准入_草稿放行() {
        assertDoesNotThrow(() -> withStatus(FormStatus.DRAFT.ordinal()).requirePublishable());
    }

    @Test
    void 发布准入_已发布拒绝文案逐字() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> withStatus(1).requirePublishable());
        assertEquals("当前状态[已发布]不允许发布", e.getMessage());
    }

    @Test
    void 发布准入_已禁用拒绝文案逐字() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> withStatus(2).requirePublishable());
        assertEquals("当前状态[已禁用]不允许发布", e.getMessage());
    }

    @Test
    void 发布准入_已删除拒绝文案逐字() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> withStatus(3).requirePublishable());
        assertEquals("当前状态[已删除]不允许发布", e.getMessage());
    }

    @Test
    void 发布准入_状态null按草稿放行() {
        assertDoesNotThrow(() -> withStatus(null).requirePublishable());
    }

    @Test
    void 发布准入_未知状态码回落草稿放行() {
        assertDoesNotThrow(() -> withStatus(99).requirePublishable());
    }

    // ==================== requireUndeployable ====================

    @Test
    void 下线准入_已发布放行() {
        assertDoesNotThrow(() -> withStatus(1).requireUndeployable());
    }

    @Test
    void 下线准入_已禁用放行允许重复下线() {
        assertDoesNotThrow(() -> withStatus(2).requireUndeployable());
    }

    @Test
    void 下线准入_草稿拒绝文案逐字() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> withStatus(0).requireUndeployable());
        assertEquals("当前状态[草稿]不允许下线", e.getMessage());
    }

    @Test
    void 下线准入_已删除拒绝文案逐字() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> withStatus(3).requireUndeployable());
        assertEquals("当前状态[已删除]不允许下线", e.getMessage());
    }

    @Test
    void 下线准入_状态null按草稿拒绝() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> withStatus(null).requireUndeployable());
        assertEquals("当前状态[草稿]不允许下线", e.getMessage());
    }

    // ==================== advanceVersionTo ====================

    @Test
    void 版本抬升_当前为null_写入新版本() {
        FormDesign form = new FormDesign();
        form.advanceVersionTo(3);
        assertEquals(3, form.getFormVersion());
    }

    @Test
    void 版本抬升_新版本更大_抬升() {
        FormDesign form = new FormDesign();
        form.setFormVersion(2);
        form.advanceVersionTo(3);
        assertEquals(3, form.getFormVersion());
    }

    @Test
    void 版本抬升_新版本更小_不回落() {
        FormDesign form = new FormDesign();
        form.setFormVersion(5);
        form.advanceVersionTo(2);
        assertEquals(5, form.getFormVersion());
    }

    @Test
    void 版本抬升_版本相同_保持() {
        FormDesign form = new FormDesign();
        form.setFormVersion(3);
        form.advanceVersionTo(3);
        assertEquals(3, form.getFormVersion());
    }

    // ==================== resolveLatestVersion ====================

    @Test
    void 最新版本_未写过版本回落1() {
        assertEquals(1, new FormDesign().resolveLatestVersion());
    }

    @Test
    void 最新版本_已写版本原样() {
        FormDesign form = new FormDesign();
        form.setFormVersion(7);
        assertEquals(7, form.resolveLatestVersion());
    }

    // ==================== applyMarketAttributes ====================

    @Test
    void 市场属性_五字段一起写入() {
        FormDesign form = new FormDesign();
        form.applyMarketAttributes("r", "b", "s", "m", "j");
        assertEquals("r", form.getRecommend());
        assertEquals("b", form.getBoutique());
        assertEquals("s", form.getSelected());
        assertEquals("m", form.getUseMost());
        assertEquals("j", form.getJustIn());
    }

    @Test
    void 市场属性_null覆写不清空其它字段() {
        FormDesign form = new FormDesign();
        form.setFormName("表单");
        form.applyMarketAttributes(null, null, null, null, null);
        assertEquals("表单", form.getFormName());
        assertNull(form.getRecommend());
    }
}