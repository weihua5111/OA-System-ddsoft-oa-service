package org.flowengine.configuration.domain.model.configuration.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 自定义皮肤实体单元测试：编辑覆盖名称与使用范围 JSON 文本并落更新审计、新增补落创建审计。
 * JSON 序列化在应用层，实体只承载文本字段。
 */
@Tag("dev")
@Tag("local")
class CssSettingTest {

    @Test
    void applyEdit_名称与JSON文本并落更新审计() {
        CssSetting setting = new CssSetting();

        setting.applyEdit("皮肤", "[{\"userId\":\"u9\"}]", null, "u1");

        assertEquals("皮肤", setting.getName());
        assertEquals("[{\"userId\":\"u9\"}]", setting.getUseMemberList());
        assertNull(setting.getDepartmentList());
        assertEquals("u1", setting.getUpdateBy());
        assertNotNull(setting.getUpdateTime());
        assertNull(setting.getCreateBy());
        assertNull(setting.getCreateTime());
    }

    @Test
    void stampCreateAudit_只落创建审计() {
        CssSetting setting = new CssSetting();
        setting.applyEdit("皮肤", null, null, "u1");

        setting.stampCreateAudit("u1");

        assertEquals("u1", setting.getCreateBy());
        assertNotNull(setting.getCreateTime());
        assertEquals("u1", setting.getUpdateBy());
    }
}