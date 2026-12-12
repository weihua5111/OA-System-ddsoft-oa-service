package org.flowengine.superform.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 超级表单实例记录关联实体创建缺省单元测试：业务类型/记录ID trim、删除标志 0。
 */
@Tag("dev")
@Tag("local")
class SuperFormInstanceRecordTest {

    @Test
    void 关联缺省_trim与删除标志0() {
        SuperFormInstanceRecord record = new SuperFormInstanceRecord()
                .initForCreate(9L, 5L, " task ", " 9 ", "U1");
        assertEquals(9L, record.getId());
        assertEquals(5L, record.getInstanceId());
        assertEquals("task", record.getBizType());
        assertEquals("9", record.getBizId());
        assertEquals("U1", record.getCreateBy());
        assertEquals("0", record.getDelFlag());
        assertNotNull(record.getCreateTime());
    }
}