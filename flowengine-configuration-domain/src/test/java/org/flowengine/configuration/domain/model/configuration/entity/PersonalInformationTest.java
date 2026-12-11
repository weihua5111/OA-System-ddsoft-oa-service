package org.flowengine.configuration.domain.model.configuration.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 个人信息实体单元测试：新建落创建审计（更新审计保持 null）、更新只改展示字段不动归属。
 */
@Tag("dev")
@Tag("local")
class PersonalInformationTest {

    @Test
    void initForCreate_落归属与创建审计_更新审计为null() {
        PersonalInformation info = PersonalInformation.initForCreate("u1", "h", "hv", "d");

        assertEquals("u1", info.getUserId());
        assertEquals("h", info.getHomeType());
        assertEquals("hv", info.getHomeTypeValue());
        assertEquals("d", info.getDesktopToolStyle());
        assertEquals("u1", info.getCreateBy());
        assertNotNull(info.getCreateTime());
        assertNull(info.getUpdateBy());
        assertNull(info.getUpdateTime());
    }

    @Test
    void applyHomeSetting_改三字段与更新审计_不动归属与创建审计() {
        PersonalInformation info = PersonalInformation.initForCreate("u1", "old", "oldv", "oldd");
        LocalDateTime createTime = info.getCreateTime();
        info.setCreateBy("creator");

        info.applyHomeSetting("new", "newv", "newd", "u2");

        assertEquals("new", info.getHomeType());
        assertEquals("newv", info.getHomeTypeValue());
        assertEquals("newd", info.getDesktopToolStyle());
        assertEquals("u2", info.getUpdateBy());
        assertNotNull(info.getUpdateTime());
        assertEquals("u1", info.getUserId());
        assertEquals("creator", info.getCreateBy());
        assertEquals(createTime, info.getCreateTime());
    }
}