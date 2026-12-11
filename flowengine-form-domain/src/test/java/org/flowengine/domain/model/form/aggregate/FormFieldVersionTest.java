package org.flowengine.domain.model.form.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 表单字段版本聚合根创建缺省测试。
 */
@Tag("dev")
class FormFieldVersionTest {

    @Test
    void 创建缺省_业务字段透传() {
        FormFieldVersion version = FormFieldVersion.initForCreate("f1", "prop", 2, "{}", "u1", "张三");
        assertEquals("f1", version.getFormId());
        assertEquals("prop", version.getFieldProp());
        assertEquals(2, version.getVersionNo());
        assertEquals("{}", version.getFieldContent());
        assertEquals("u1", version.getCreateBy());
        assertEquals("张三", version.getCreateByName());
    }

    @Test
    void 创建缺省_delFlag0创建时间非空更新时间不写() {
        FormFieldVersion version = FormFieldVersion.initForCreate("f1", "prop", 1, "{}", "u1", "张三");
        assertEquals(0, version.getDelFlag());
        assertNotNull(version.getCreateTime());
        assertNull(version.getUpdateTime());
        assertNull(version.getId());
    }
}