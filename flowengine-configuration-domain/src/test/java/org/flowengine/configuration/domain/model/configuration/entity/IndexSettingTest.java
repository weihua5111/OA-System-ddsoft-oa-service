package org.flowengine.configuration.domain.model.configuration.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 首页设置实体单元测试：编辑覆盖六字段并落更新审计、新增补落创建审计。
 */
@Tag("dev")
@Tag("local")
class IndexSettingTest {

    @Test
    void applyEdit_六字段逐一拷贝并落更新审计() {
        IndexSetting setting = new IndexSetting();

        setting.applyEdit("grid", "v", "c", "t", "col", "th", "u1");

        assertEquals("grid", setting.getLayoutType());
        assertEquals("v", setting.getTypeValue());
        assertEquals("c", setting.getContent());
        assertEquals("t", setting.getThematicType());
        assertEquals("col", setting.getThematicColumn());
        assertEquals("th", setting.getThematic());
        assertEquals("u1", setting.getUpdateBy());
        assertNotNull(setting.getUpdateTime());
        assertNull(setting.getCreateBy());
        assertNull(setting.getCreateTime());
    }

    @Test
    void stampCreateAudit_只落创建审计() {
        IndexSetting setting = new IndexSetting();
        setting.applyEdit("grid", null, null, null, null, null, "u1");

        setting.stampCreateAudit("u1");

        assertEquals("u1", setting.getCreateBy());
        assertNotNull(setting.getCreateTime());
        assertEquals("u1", setting.getUpdateBy());
    }
}