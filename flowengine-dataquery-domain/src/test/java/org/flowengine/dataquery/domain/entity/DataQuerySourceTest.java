package org.flowengine.dataquery.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 原表格留存实体单元测试：未留存守卫（null 实体 / null 内容 / 空内容同一文案）。
 */
@Tag("dev")
@Tag("local")
class DataQuerySourceTest {

    private static final String MESSAGE = "原表格文件未留存，无法重新解析；请重新上传表格";

    @Test
    void 留存守卫_null实体拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> DataQuerySource.requireStored(null));
        assertEquals(MESSAGE, e.getMessage());
        assertEquals(DataQueryCodes.BAD_REQUEST, e.getCode());
    }

    @Test
    void 留存守卫_null内容拒绝() {
        assertEquals(MESSAGE, assertThrows(ServiceException.class,
                () -> DataQuerySource.requireStored(new DataQuerySource())).getMessage());
    }

    @Test
    void 留存守卫_空内容拒绝() {
        assertEquals(MESSAGE, assertThrows(ServiceException.class,
                () -> DataQuerySource.requireStored(new DataQuerySource().setContent(new byte[0]))).getMessage());
    }

    @Test
    void 留存守卫_非空原样返回() {
        DataQuerySource source = new DataQuerySource().setContent(new byte[]{1});
        assertSame(source, DataQuerySource.requireStored(source));
    }
}