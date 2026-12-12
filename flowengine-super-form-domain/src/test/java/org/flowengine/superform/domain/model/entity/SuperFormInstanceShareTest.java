package org.flowengine.superform.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 超级表单分享关系实体创建缺省单元测试。
 */
@Tag("dev")
@Tag("local")
class SuperFormInstanceShareTest {

    @Test
    void 分享缺省_登记双方与删除标志0_主键不在此设置() {
        SuperFormInstanceShare share = new SuperFormInstanceShare().initForShare(5L, "U8", "U1");
        assertEquals(5L, share.getInstanceId());
        assertEquals("U8", share.getUserId());
        assertEquals("U1", share.getSharedBy());
        assertEquals("0", share.getDelFlag());
        assertNotNull(share.getCreateTime());
        assertNull(share.getId());
    }
}