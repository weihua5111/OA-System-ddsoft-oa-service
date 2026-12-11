package org.flowengine.form.domain.model.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 应用分类权限类型码常量测试：保存与详情分流共用的单一真源，码值逐字。
 */
@Tag("dev")
class AppClassifyPermissionTest {

    @Test
    void 权限类型码_用户部门角色逐字() {
        assertEquals("1", AppClassifyPermission.TYPE_USER);
        assertEquals("2", AppClassifyPermission.TYPE_OFFICE);
        assertEquals("3", AppClassifyPermission.TYPE_ROLE);
    }
}