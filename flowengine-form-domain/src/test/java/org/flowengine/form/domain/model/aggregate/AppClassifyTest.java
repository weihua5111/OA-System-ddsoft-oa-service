package org.flowengine.form.domain.model.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 应用分类聚合根根节点判定测试。
 */
@Tag("dev")
class AppClassifyTest {

    private AppClassify withParent(String parentId) {
        AppClassify classify = new AppClassify();
        classify.setParentId(parentId);
        return classify;
    }

    @Test
    void 根判定_parentId为0是根() {
        assertTrue(withParent("0").isRoot());
    }

    @Test
    void 根判定_parentId为null是根() {
        assertTrue(withParent(null).isRoot());
    }

    @Test
    void 根判定_非0父级不是根() {
        assertFalse(withParent("p1").isRoot());
    }

    @Test
    void 根判定_空串不是根() {
        // 存量口径：只认 "0" 与 null，空串不算根
        assertFalse(withParent("").isRoot());
    }
}