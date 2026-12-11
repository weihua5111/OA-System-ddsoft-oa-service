package org.flowengine.dataquery.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.value.ColumnDef;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 表格行实体单元测试：查询列变更后重建 match_key 的归一化口径与索引上限闸门。
 */
@Tag("dev")
@Tag("local")
class DataQueryRowTest {

    private static DataQueryRow row(Integer rowNo, Map<String, String> vals) {
        return new DataQueryRow().setRowNo(rowNo).setVals(new LinkedHashMap<>(vals));
    }

    @Test
    void 重建_按新查询列顺序trim转小写() {
        DataQueryRow row = row(2, Map.of("0", " 张三 ", "1", " ABC "));
        row.rebuildMatchKey(List.of(ColumnDef.of(1, "工号"), ColumnDef.of(0, "姓名")));
        assertEquals("abc\u0001张三", row.getMatchKey());
    }

    @Test
    void 重建_缺失列落空段() {
        DataQueryRow row = row(2, Map.of("0", "张三"));
        row.rebuildMatchKey(List.of(ColumnDef.of(0, "姓名"), ColumnDef.of(5, "缺失")));
        assertEquals("张三\u0001", row.getMatchKey());
    }

    @Test
    void 重建_600字符恰好放行() {
        DataQueryRow row = row(2, Map.of("0", "x".repeat(600)));
        row.rebuildMatchKey(List.of(ColumnDef.of(0, "姓名")));
        assertEquals(600, row.getMatchKey().length());
    }

    @Test
    void 重建_601字符按行号拦截文案逐字() {
        DataQueryRow row = row(5, Map.of("0", "x".repeat(601)));
        ServiceException e = assertThrows(ServiceException.class,
                () -> row.rebuildMatchKey(List.of(ColumnDef.of(0, "姓名"))));
        assertEquals("原表格第 5 行的查询列取值合计 601 个字符，超过索引上限 600 个字符；请减少查询列或重新上传表格",
                e.getMessage());
        assertEquals(DataQueryCodes.BAD_REQUEST, e.getCode());
    }

    @Test
    void 重建_分隔符防止拼接碰撞() {
        DataQueryRow left = row(2, Map.of("0", "AB", "1", "C"));
        DataQueryRow right = row(2, Map.of("0", "A", "1", "BC"));
        List<ColumnDef> columns = List.of(ColumnDef.of(0, "甲"), ColumnDef.of(1, "乙"));
        left.rebuildMatchKey(columns);
        right.rebuildMatchKey(columns);
        assertEquals("ab\u0001c", left.getMatchKey());
        assertEquals("a\u0001bc", right.getMatchKey());
    }
}