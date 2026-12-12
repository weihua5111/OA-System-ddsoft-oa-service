package org.flowengine.dataquery.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.value.ColumnDef;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 数据查询配置实体规则单元测试（dataquery 域首批实体测试）。
 * 锁定自应用服务收进的纯规则：乐观锁冲突、表头口径变更判定、
 * 公共字段缺省（patch 新值）、创建缺省、列快照守卫、查询列变更判定。
 */
@Tag("dev")
@Tag("local")
class DataQueryConfigTest {

    private static ServiceException expect(Runnable call) {
        return assertThrows(ServiceException.class, call::run);
    }

    // ==================== 乐观锁 ====================

    void 版本校验_提交方未带版本跳过() {
        assertDoesNotThrow(() -> {
            new DataQueryConfig().setVersion(3).requireVersionMatch(null);
        });
    }

    void 版本校验_当前版本为空跳过() {
        assertDoesNotThrow(() -> {
            new DataQueryConfig().requireVersionMatch(2);
        });
    }

    void 版本校验_一致放行() {
        assertDoesNotThrow(() -> {
            new DataQueryConfig().setVersion(3).requireVersionMatch(3);
        });
    }

    @Test
    void 版本校验_冲突文案与412码逐字() {
        ServiceException e = expect(() -> new DataQueryConfig().setVersion(3).requireVersionMatch(2));
        assertEquals("配置已被他人修改，请刷新后重试", e.getMessage());
        assertEquals(412, e.getCode());
    }

    // ==================== 表头口径变更 ====================

    @Test
    void 口径变更_入参null视为不改() {
        DataQueryConfig config = new DataQueryConfig().setHeaderRow(1).setStartRow(2);
        assertFalse(config.isShapeChanged(null, null));
    }

    @Test
    void 口径变更_表头行或开始行任一变化即变() {
        DataQueryConfig config = new DataQueryConfig().setHeaderRow(1).setStartRow(2);
        assertTrue(config.isShapeChanged(2, null));
        assertTrue(config.isShapeChanged(null, 3));
        assertFalse(config.isShapeChanged(1, 2));
    }

    @Test
    void 口径变更_当前值为null而新值非null视为变() {
        assertTrue(new DataQueryConfig().isShapeChanged(1, null));
    }

    // ==================== 公共字段缺省 ====================

    @Test
    void 公共字段_名称trim_次数null落0_匿名null视为放开() {
        DataQueryConfig config = new DataQueryConfig()
                .applyCommonSettings(" 员工查询 ", "logo", "提示", null, null, null);
        assertEquals("员工查询", config.getSysName());
        assertEquals("logo", config.getLogoUrl());
        assertEquals("提示", config.getPromptText());
        assertEquals(0, config.getQueryLimit());
        assertNull(config.getDeadline());
        assertEquals(DataQueryCodes.ANONYMOUS_ON, config.getAnonymousFlag());
    }

    @Test
    void 公共字段_名称null落null不抛异常() {
        DataQueryConfig config = new DataQueryConfig().applyCommonSettings(null, null, null, 5, null, Boolean.TRUE);
        assertNull(config.getSysName());
        assertEquals(5, config.getQueryLimit());
        assertEquals(DataQueryCodes.ANONYMOUS_ON, config.getAnonymousFlag());
    }

    @Test
    void 公共字段_匿名只有显式false才关闭() {
        assertEquals(DataQueryCodes.ANONYMOUS_OFF,
                new DataQueryConfig().applyCommonSettings("名", null, null, null, null, Boolean.FALSE).getAnonymousFlag());
        assertEquals(DataQueryCodes.ANONYMOUS_ON,
                new DataQueryConfig().applyCommonSettings("名", null, null, null, null, Boolean.TRUE).getAnonymousFlag());
    }

    @Test
    void 公共字段_截止时间精确到分秒位补59() {
        DataQueryConfig config = new DataQueryConfig()
                .applyCommonSettings("名", null, null, null, "2026-11-30 12:00", null);
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), config.getDeadline());
    }

    @Test
    void 公共字段_截止时间非法文案逐字() {
        ServiceException e = expect(() -> new DataQueryConfig()
                .applyCommonSettings("名", null, null, null, "2026/11/30", null));
        assertEquals("截止时间格式不正确，请使用「yyyy-MM-dd HH:mm」或日期选择器选择", e.getMessage());
        assertEquals(DataQueryCodes.BAD_REQUEST, e.getCode());
    }

    // ==================== 解析口径与创建缺省 ====================

    @Test
    void 解析口径_五个字段一起写() {
        List<ColumnDef> columns = List.of(ColumnDef.of(0, "姓名"), ColumnDef.of(1, "工号"));
        List<ColumnDef> result = List.of(ColumnDef.of(1, "工号"));
        List<ColumnDef> query = List.of(ColumnDef.of(0, "姓名"));
        DataQueryConfig config = new DataQueryConfig().applyParseShape(2, 3, columns, result, query);
        assertEquals(2, config.getHeaderRow());
        assertEquals(3, config.getStartRow());
        assertSame(columns, config.getColumnNames());
        assertSame(result, config.getResultColumns());
        assertSame(query, config.getQueryColumns());
    }

    @Test
    void 创建缺省_启用未删除版本1() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 0, 0);
        DataQueryConfig config = new DataQueryConfig().initForCreate("abcd1234", 7, "f.xlsx", "admin", now);
        assertEquals("abcd1234", config.getAccessCode());
        assertEquals(DataQueryCodes.STATUS_ENABLED, config.getStatus());
        assertEquals("0", config.getDelFlag());
        assertEquals(1, config.getVersion());
        assertEquals(7, config.getDataRowCount());
        assertEquals("f.xlsx", config.getFileName());
        assertEquals("admin", config.getCreateBy());
        assertEquals(now, config.getCreateTime());
    }

    // ==================== 列快照与查询列变更 ====================

    @Test
    void 列快照_null与空同样拒绝() {
        assertEquals("原有表格列信息缺失，请重新上传表格",
                expect(() -> new DataQueryConfig().setColumnNames(null).requireColumnSnapshot()).getMessage());
        assertEquals("原有表格列信息缺失，请重新上传表格",
                expect(() -> new DataQueryConfig().setColumnNames(new ArrayList<>()).requireColumnSnapshot()).getMessage());
    }

    @Test
    void 列快照_非空原样返回() {
        List<ColumnDef> known = new ArrayList<>(List.of(ColumnDef.of(0, "姓名")));
        assertSame(known, new DataQueryConfig().setColumnNames(known).requireColumnSnapshot());
    }

    @Test
    void 查询列变更_只比下标顺序不比列名() {
        DataQueryConfig config = new DataQueryConfig()
                .setQueryColumns(new ArrayList<>(List.of(ColumnDef.of(0, "姓名"))));
        assertFalse(config.queryColumnsChanged(List.of(ColumnDef.of(0, "改名的列"))));
        assertTrue(config.queryColumnsChanged(List.of(ColumnDef.of(1, "姓名"))));
    }

    @Test
    void 查询列变更_顺序与长度敏感_null视为不同() {
        DataQueryConfig config = new DataQueryConfig()
                .setQueryColumns(new ArrayList<>(List.of(ColumnDef.of(0, "甲"), ColumnDef.of(1, "乙"))));
        assertTrue(config.queryColumnsChanged(List.of(ColumnDef.of(1, "乙"), ColumnDef.of(0, "甲"))));
        assertTrue(config.queryColumnsChanged(List.of(ColumnDef.of(0, "甲"))));
        assertTrue(config.queryColumnsChanged(null));
    }

    // ==================== 既有谓词锁底 ====================

    @Test
    void 匿名判定_null按关闭处理避免误放开() {
        assertFalse(new DataQueryConfig().isAnonymousAllowed());
        assertFalse(new DataQueryConfig().setAnonymousFlag("0").isAnonymousAllowed());
        assertTrue(new DataQueryConfig().setAnonymousFlag("1").isAnonymousAllowed());
    }

    @Test
    void 启用与不限次数判定() {
        assertTrue(new DataQueryConfig().setStatus("1").isEnabled());
        assertFalse(new DataQueryConfig().setStatus("0").isEnabled());
        assertFalse(new DataQueryConfig().isEnabled());
        assertTrue(new DataQueryConfig().isUnlimitedQueries());
        assertTrue(new DataQueryConfig().setQueryLimit(0).isUnlimitedQueries());
        assertTrue(new DataQueryConfig().setQueryLimit(-1).isUnlimitedQueries());
        assertFalse(new DataQueryConfig().setQueryLimit(1).isUnlimitedQueries());
    }
}