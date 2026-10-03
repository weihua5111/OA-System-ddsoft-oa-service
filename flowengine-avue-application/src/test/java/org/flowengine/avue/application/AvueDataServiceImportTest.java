package org.flowengine.avue.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.avue.application.support.AvueInstanceColumnService;
import org.flowengine.avue.application.support.AvueSubmitHook;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261003-chenweihua：G3 表格 Excel 导入（批量直存）服务层单测。
 * <p>
 * 意图：钉死批量导入的行为契约——
 * ①仅 crud 直存行为放行，freeflow/process 一律拒绝（导入不能绕过流程语义）；
 * ②整批单事务，任一行无可写字段即整批回滚（不静默吞坏行）；
 * ③过滤逻辑复用新增单行的同名白名单通道（未知列/下划线系统键自然剔除）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AvueDataServiceImportTest {

    @Mock
    private AvueBindingService bindingService;
    @Mock
    private AvueTableMetaService tableMetaService;
    @Mock
    private AvueInstanceColumnService instanceColumnService;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private List<AvueSubmitHook> submitHooks;
    @Mock
    private FormulaConfigService formulaConfigService;

    @InjectMocks
    private AvueDataService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("U1");
        loginHelper.when(LoginHelper::getDeptId).thenReturn(10L);
        // G4：默认无公式/汇总配置，避免 mock 返回 null 让写链路 NPE；
        // lenient：空行/非 crud 行为等提前抛错的用例不会走到 resolve
        lenient().when(formulaConfigService.resolve(anyString())).thenReturn(FormulaConfigService.RuntimeConfig.EMPTY);
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
    }

    private static FrmFieldMetaPO meta(String fieldName, String dbType) {
        FrmFieldMetaPO m = new FrmFieldMetaPO();
        m.setTableId(1L);
        m.setFieldName(fieldName);
        m.setDbColumn("f_" + fieldName);
        m.setDbComment(fieldName);
        m.setDbType(dbType);
        m.setDbLength(255);
        m.setDbDecimal(0);
        m.setNullable((short) 1);
        m.setWidgetType("input");
        return m;
    }

    private FreestandingMeta meta() {
        return new FreestandingMeta(
                new AvueTableMetaService.TableMeta("fe_frm_fd_1_v1", "fd_1", 1, List.of(
                        meta("name", "VARCHAR"),
                        meta("age", "INT"))));
    }

    private FeAvueBinding binding(String behavior) {
        return new FeAvueBinding().setConfigId("cfg1").setBindType("form")
                .setFormKey("fd_1").setFormVersion(1).setAddBehavior(behavior).setRowScope("self");
    }

    private void bind(String behavior, AvueTableMetaService.TableMeta meta) {
        when(bindingService.resolve("cfg1")).thenReturn(binding(behavior));
        when(tableMetaService.resolve("fd_1", 1)).thenReturn(meta);
    }

    private String capturedInsertSql() {
        // 取最后一次 INSERT 的 SQL（调用次数由各用例单独 verify，此处只捕获）
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, atLeastOnce()).queryForObject(captor.capture(), any(Class.class), any(Object[].class));
        return captor.getValue();
    }

    @Test
    void importCrudRowsInsertsAllInOneBatch() {
        AvueTableMetaService.TableMeta meta = meta().meta;
        bind("crud", meta);
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class)))
                .thenReturn(1L, 2L);

        Map<String, Object> result = service.importRows("cfg1", List.of(
                Map.of("name", "张三", "age", 30),
                Map.of("name", "李四", "age", 31)));

        assertEquals(2, result.get("total"));
        assertEquals(2, result.get("success"));
        // 每行一条 INSERT RETURNING id
        verify(jdbcTemplate, times(2)).queryForObject(anyString(), any(Class.class), any(Object[].class));
        String sql = capturedInsertSql();
        assertTrue(sql.startsWith("INSERT INTO"));
        assertTrue(sql.contains("f_name"));
        assertTrue(sql.contains("f_age"));
    }

    @Test
    void importEmptyRowsThrows() {
        AvueTableMetaService.TableMeta meta = meta().meta;
        bind("crud", meta);
        assertThrows(ServiceException.class, () -> service.importRows("cfg1", List.of()));
        verify(jdbcTemplate, never()).queryForObject(anyString(), any(Class.class), any(Object[].class));
    }

    @Test
    void importNullRowsThrows() {
        AvueTableMetaService.TableMeta meta = meta().meta;
        bind("crud", meta);
        assertThrows(ServiceException.class, () -> service.importRows("cfg1", null));
        verify(jdbcTemplate, never()).queryForObject(anyString(), any(Class.class), any(Object[].class));
    }

    @Test
    void importRejectsNonCrudBehavior() {
        AvueTableMetaService.TableMeta meta = meta().meta;
        bind("freeflow", meta);

        assertThrows(ServiceException.class, () -> service.importRows("cfg1", List.of(Map.of("name", "x"))));
        verify(jdbcTemplate, never()).queryForObject(anyString(), any(Class.class), any(Object[].class));
    }

    @Test
    void importDropsUnknownAndSystemKeys() {
        AvueTableMetaService.TableMeta meta = meta().meta;
        bind("crud", meta);
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class))).thenReturn(1L);

        service.importRows("cfg1", List.of(Map.of(
                "name", "张三",
                "_freeflow", Map.of("targetUsers", List.of("U9")),
                "hack_col", "x",
                "id", "999")));

        String sql = capturedInsertSql();
        assertFalse(sql.contains("hack_col"));
        assertFalse(sql.contains("_freeflow"));
        // 系统键 id 不在白名单，同样被剔除（物理表主键由 RETURNING 生成）
        assertFalse(sql.contains("\"id\""));
    }

    /**
     * 第二条无任何可写字段（系统键/下划线键被剔除）→ 中断导入并报行号。
     * 首条 INSERT 已执行，但 @Transactional 会在异常时整批回滚（回滚语义由 Spring 保证，
     * 本单测只钉"不静默吞坏行、报第几行"这一业务契约）。
     */
    @Test
    void importRowWithNoWritableFieldAbortsBatch() {
        AvueTableMetaService.TableMeta meta = meta().meta;
        bind("crud", meta);
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class))).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.importRows("cfg1", List.of(
                Map.of("name", "张三"),
                Map.of("_freeflow", Map.of("targetUsers", List.of("U1"))))));

        assertTrue(ex.getMessage().contains("第 2 行"));
        // 第一条正常插入（一次 INSERT），第二条在没有可写字段的校验处失败
        verify(jdbcTemplate, times(1)).queryForObject(anyString(), any(Class.class), any(Object[].class));
    }

    /** 测试内小载体：避免与业务类名混淆 */
    private record FreestandingMeta(AvueTableMetaService.TableMeta meta) {
    }
}