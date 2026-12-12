package org.flowengine.superform.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 超级表格定义实体快照固化缺省单元测试：状态/删除标志 0、创建与更新人/时间一致。
 */
@Tag("dev")
@Tag("local")
class SuperFormTableDefTest {

    @Test
    void 快照缺省_状态删除标志0_创建更新一致() {
        SuperFormTableDef def = new SuperFormTableDef()
                .initForCreate(9L, 3L, "fe_sf_tbl_3", "[{\"prop\":\"f_a\"}]", "U1");
        assertEquals(9L, def.getId());
        assertEquals(3L, def.getConfigId());
        assertEquals("fe_sf_tbl_3", def.getTableName());
        assertEquals("[{\"prop\":\"f_a\"}]", def.getColumnJson());
        assertEquals("0", def.getStatus());
        assertEquals("0", def.getDelFlag());
        assertEquals("U1", def.getCreateBy());
        assertEquals("U1", def.getUpdateBy());
        assertNotNull(def.getCreateTime());
        assertNotNull(def.getUpdateTime());
    }
}