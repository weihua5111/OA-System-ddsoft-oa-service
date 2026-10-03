package org.flowengine.avue.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.AvueFieldRef;
import org.flowengine.avue.domain.repository.AvueFieldRefRepository;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261003-chenweihua：G3 数据引用增强（跨表过滤 / 级联）服务层单测。
 * <p>
 * 意图：钉死 ref 端点的行为契约——
 * ①固定值过滤（filterValue）走缓存且行为与 G2 完全一致（回归护栏）；
 * ②级联（filterFromRow）的过滤值必须由 rowValue 提供，父字段未选时返回空列表且不查库；
 * ③级联结果随行变化，带 rowValue 的请求一律绕过缓存，避免串行脏选项；
 * ④过滤列仍走白名单，非法列名直接返回空（防注入，不拼进 SQL）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AvueFieldRefServiceTest {

    @Mock
    private AvueFieldRefRepository refRepository;
    @Mock
    private AvueTableMetaService tableMetaService;
    @Mock
    private JdbcTemplate jdbcTemplate;

    /** ObjectMapper 必须为真实实例（parser 无状态可复用），mock 会吞掉 JSON 解析语义 */
    private AvueFieldRefService service;

    @BeforeEach
    void createService() {
        service = new AvueFieldRefService(refRepository, tableMetaService, jdbcTemplate, new ObjectMapper());
    }

    /** 引用表元信息：3 个登记列（含过滤列 f_dept） */
    private AvueTableMetaService.TableMeta refMeta() {
        return new AvueTableMetaService.TableMeta("fe_frm_fd_2_v1", "fd_2", 1, List.of(
                meta("name", "姓名", "VARCHAR"),
                meta("dept", "部门", "VARCHAR"),
                meta("emp_no", "工号", "VARCHAR")));
    }

    private static FrmFieldMetaPO meta(String fieldName, String comment, String dbType) {
        FrmFieldMetaPO m = new FrmFieldMetaPO();
        m.setTableId(2L);
        m.setFieldName(fieldName);
        m.setDbColumn("f_" + fieldName);
        m.setDbComment(comment);
        m.setDbType(dbType);
        m.setDbLength(255);
        m.setDbDecimal(0);
        m.setNullable((short) 1);
        m.setWidgetType("input");
        return m;
    }

    private AvueFieldRef ref(String refType, String refConfig) {
        return new AvueFieldRef().setConfigId("cfg1").setFieldProp("emp").setRefType(refType).setRefConfig(refConfig);
    }

    private String config(String extra) {
        return "{\"source\":\"fd_2\",\"labelField\":\"name\",\"valueField\":\"emp_no\"" + extra + "}";
    }

    private String capturedSql() {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(captor.capture(), any(Object[].class));
        return captor.getValue();
    }

    // ==================== 固定值过滤（G2 回归护栏） ====================

    @Test
    void fixedFilterKeepsExistingBehaviorAndIsCached() {
        when(refRepository.selectByConfigAndField("cfg1", "emp"))
                .thenReturn(ref("table", config(",\"filterField\":\"dept\",\"filterValue\":\"D1\"")));
        when(tableMetaService.resolve(eq("fd_2"), any())).thenReturn(refMeta());
        when(jdbcTemplate.queryForList(any(String.class), any(Object[].class)))
                .thenReturn(List.of(Map.of("label", "张三", "value", "1001")));

        List<Map<String, Object>> first = service.options("cfg1", "emp", null);
        List<Map<String, Object>> second = service.options("cfg1", "emp");

        assertEquals(1, first.size());
        assertEquals("张三", first.get(0).get("label"));
        assertTrue(capturedSql().contains("f_dept\" = ?"));
        // 两次调用只查一次库：固定过滤结果可安全缓存
        verify(jdbcTemplate, times(1)).queryForList(any(String.class), any(Object[].class));
        assertEquals(second, first);
    }

    // ==================== 级联（filterFromRow + rowValue） ====================

    @Test
    void cascadeUsesRowValueAsFilter() {
        when(refRepository.selectByConfigAndField("cfg1", "emp"))
                .thenReturn(ref("table", config(",\"filterField\":\"dept\",\"filterFromRow\":\"dept\"")));
        when(tableMetaService.resolve(eq("fd_2"), any())).thenReturn(refMeta());
        when(jdbcTemplate.queryForList(any(String.class), any(Object[].class)))
                .thenReturn(List.of(Map.of("label", "李四", "value", "1002")));

        List<Map<String, Object>> options = service.options("cfg1", "emp", "D2");

        assertEquals(1, options.size());
        assertTrue(capturedSql().contains("f_dept\" = ?"));
        verify(jdbcTemplate).queryForList(any(String.class), eq("D2"));
    }

    @Test
    void cascadeWithoutRowValueReturnsEmptyAndSkipsDb() {
        when(refRepository.selectByConfigAndField("cfg1", "emp"))
                .thenReturn(ref("table", config(",\"filterField\":\"dept\",\"filterFromRow\":\"dept\"")));

        List<Map<String, Object>> options = service.options("cfg1", "emp", null);

        assertTrue(options.isEmpty());
        verify(jdbcTemplate, never()).queryForList(any(String.class), any(Object[].class));
    }

    @Test
    void cascadeRequestsAreNeverCached() {
        when(refRepository.selectByConfigAndField("cfg1", "emp"))
                .thenReturn(ref("table", config(",\"filterField\":\"dept\",\"filterFromRow\":\"dept\"")));
        when(tableMetaService.resolve(eq("fd_2"), any())).thenReturn(refMeta());
        when(jdbcTemplate.queryForList(any(String.class), any(Object[].class))).thenReturn(List.of());

        service.options("cfg1", "emp", "D1");
        service.options("cfg1", "emp", "D2");
        service.options("cfg1", "emp", "D1");

        // 级联选项随行变化，每次带 rowValue 都必须实时查库
        verify(jdbcTemplate, times(3)).queryForList(any(String.class), any(Object[].class));
    }

    // ==================== 白名单防护 ====================

    @Test
    void invalidFilterColumnReturnsEmpty() {
        when(refRepository.selectByConfigAndField("cfg1", "emp"))
                .thenReturn(ref("table", config(",\"filterField\":\"evil_col\",\"filterValue\":\"x\"")));
        when(tableMetaService.resolve(eq("fd_2"), any())).thenReturn(refMeta());

        List<Map<String, Object>> options = service.options("cfg1", "emp", null);

        assertTrue(options.isEmpty());
        verify(jdbcTemplate, never()).queryForList(any(String.class), any(Object[].class));
    }

    @Test
    void unknownRefTypeReturnsEmpty() {
        when(refRepository.selectByConfigAndField("cfg1", "emp"))
                .thenReturn(ref("sql", config("")));

        List<Map<String, Object>> options = service.options("cfg1", "emp", null);

        assertTrue(options.isEmpty());
        verify(jdbcTemplate, never()).queryForList(any(String.class), any(Object[].class));
    }
}