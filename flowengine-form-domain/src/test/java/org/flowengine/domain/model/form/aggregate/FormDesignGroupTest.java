package org.flowengine.domain.model.form.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 表单设计分类聚合根规则测试。
 *
 * <p>子链拼接（含 null 字面量存量语义）与更新补丁（null 覆写）。
 */
@Tag("dev")
class FormDesignGroupTest {

    @Test
    void 子链拼接_父链加横杠加自身id() {
        FormDesignGroup group = FormDesignGroup.create("分类", 1, "1");
        group.setId("2");
        group.setParentIds("0,1");
        assertEquals("0,1-2", group.childParentChain());
    }

    @Test
    void 子链拼接_parentIds为null拼出null字面量() {
        FormDesignGroup group = FormDesignGroup.create("分类", 1, "0");
        group.setId("2");
        group.setParentIds(null);
        assertEquals("null-2", group.childParentChain());
    }

    @Test
    void 子链拼接_id为null拼出null字面量() {
        FormDesignGroup group = FormDesignGroup.create("分类", 1, "0");
        group.setParentIds("0");
        assertEquals("0-null", group.childParentChain());
    }

    @Test
    void 更新补丁_null覆写名称与排序() {
        FormDesignGroup group = FormDesignGroup.create("旧名", 9, "0");
        group.applyUpdate(null, null, "u1", "张三");
        assertNull(group.getName());
        assertNull(group.getSortNo());
    }

    @Test
    void 更新补丁_记录更新人与更新时间() {
        FormDesignGroup group = FormDesignGroup.create("旧名", 9, "0");
        group.applyUpdate("新名", 3, "u1", "张三");
        assertEquals("新名", group.getName());
        assertEquals(3, group.getSortNo());
        assertEquals("u1", group.getUpdateUserId());
        assertEquals("张三", group.getUpdateUserName());
        assertNotNull(group.getUpdateTime());
    }

    @Test
    void 更新补丁_不动创建信息与父级() {
        FormDesignGroup group = FormDesignGroup.create("旧名", 9, "p1");
        group.setCreateUserId("creator");
        group.applyUpdate("新名", 3, "u1", "张三");
        assertEquals("creator", group.getCreateUserId());
        assertEquals("p1", group.getParentId());
        assertEquals(0, group.getDelFlag());
    }
}