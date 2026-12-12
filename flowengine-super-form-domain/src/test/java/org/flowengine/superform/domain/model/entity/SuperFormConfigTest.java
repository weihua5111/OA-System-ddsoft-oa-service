package org.flowengine.superform.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 超级表单配置实体纯规则单元测试：创建/评论准入守卫、标题栏与评论开关、评论标签拆分。
 */
@Tag("dev")
@Tag("local")
class SuperFormConfigTest {

    @Test
    void 创建准入_停用拒绝_正常放行() {
        new SuperFormConfig().setStatus("0").requireEnabled();
        new SuperFormConfig().setStatus(null).requireEnabled();
        assertEquals("该超级表单配置已停用，无法创建实例",
                assertThrows(ServiceException.class,
                        () -> new SuperFormConfig().setStatus("1").requireEnabled()).getMessage());
    }

    @Test
    void 创建准入_未绑主表表单拒绝() {
        new SuperFormConfig().setMainFormId(7).requireMainFormBound();
        assertEquals("该配置未绑定主表表单，无法创建实例",
                assertThrows(ServiceException.class,
                        () -> new SuperFormConfig().setMainFormId(null).requireMainFormBound()).getMessage());
    }

    @Test
    void 评论准入_显式关闭拒绝_未置0放行() {
        new SuperFormConfig().setCommentEnabled("1").requireCommentEnabled();
        new SuperFormConfig().setCommentEnabled(null).requireCommentEnabled();
        assertEquals("该超级表单配置未开启评论",
                assertThrows(ServiceException.class,
                        () -> new SuperFormConfig().setCommentEnabled("0").requireCommentEnabled()).getMessage());
    }

    @Test
    void 标题栏开关_未显式置0即显示() {
        assertTrue(new SuperFormConfig().setShowTitle("1").titleVisible());
        assertTrue(new SuperFormConfig().setShowTitle(null).titleVisible());
        assertFalse(new SuperFormConfig().setShowTitle("0").titleVisible());
    }

    @Test
    void 评论开关_未显式置0即开放() {
        assertTrue(new SuperFormConfig().setCommentEnabled("1").commentAllowed());
        assertTrue(new SuperFormConfig().setCommentEnabled(null).commentAllowed());
        assertFalse(new SuperFormConfig().setCommentEnabled("0").commentAllowed());
    }

    @Test
    void 评论标签_去空白去空项去重保序() {
        assertEquals(List.of("a", "b"), new SuperFormConfig().setCommentTags(" a , b ,, a ").commentTagList());
        assertEquals(List.of(), new SuperFormConfig().setCommentTags(null).commentTagList());
        assertEquals(List.of(), new SuperFormConfig().setCommentTags(" ").commentTagList());
    }
}