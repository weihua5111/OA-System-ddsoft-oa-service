package org.flowengine.avue.application.migration;

import org.flowengine.avue.application.migration.AvueFieldDiff.Change;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.AvueFieldMigration;
import org.flowengine.avue.domain.repository.AvueFieldMigrationRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.form.application.formdata.FormSchema;
import org.flowengine.form.application.formdata.FormSchemaParser;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261003-chenweihua：G1 迁移应用服务单测（TDD：先写测试定契约，再让实现满足它）
 * <p>
 * 意图：plan/execute/rollback/history 四个行为的状态机与调用链不许漂移——
 * 状态不耦合（pending→done→rolled_back）、SQL 只重放存档脚本、CAS 失败即拒、
 * 执行后 DDL 缓存必须失效。这些是"迁移错了还能回滚"的保命逻辑，必须钉死。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AvueFieldMigrationServiceTest {

    @Mock
    private AvueTableMetaService tableMetaService;
    @Mock
    private FormSchemaParser schemaParser;
    @Mock
    private AvueFieldMigrationRepository migrationRepository;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private FormTableManagerService tableManager;

    private AvueFieldMigrationService service;

    /** 已发布物理表里登记的一列 */
    private static FrmFieldMetaPO oldColumn() {
        FrmFieldMetaPO m = new FrmFieldMetaPO();
        m.setId(100L);
        m.setTableId(2L);
        m.setFieldName("name");
        m.setDbColumn("f_name");
        m.setDbType("VARCHAR");
        m.setDbLength(255);
        m.setDbDecimal(0);
        m.setNullable((short) 1);
        m.setDbComment("名称");
        m.setOrdinal(1);
        m.setWidgetType("input");
        return m;
    }

    /** 设计态目标字段（字段名变了但标题、类型一致 → 判定为改名） */
    private static FormSchema.FieldSchema renamedField() {
        FormSchema.FieldSchema f = new FormSchema.FieldSchema();
        f.setFieldName("title");
        f.setTitle("名称");
        f.setWidgetType("input");
        f.setDbType("VARCHAR");
        f.setDbLength(255);
        f.setDbDecimal(0);
        f.setNullable(1);
        return f;
    }

    private static AvueTableMetaService.TableMeta metaOf(FrmFieldMetaPO... fields) {
        return new AvueTableMetaService.TableMeta("fe_frm_demo_v1", "fd_1", 1, List.of(fields));
    }

    private static FormSchema schemaOf(FormSchema.FieldSchema... fields) {
        FormSchema schema = new FormSchema();
        schema.setFormId(1);
        schema.setFormKey("fd_1");
        schema.setFormVersion(1);
        schema.setFields(List.of(fields));
        return schema;
    }

    @BeforeEach
    void setUp() {
        service = new AvueFieldMigrationService(tableMetaService, schemaParser,
                migrationRepository, jdbcTemplate, tableManager);
    }

    // ===================== plan =====================

    @Test
    void plan_formNotPublished_throws() {
        // Arrange
        when(tableMetaService.resolve("fd_9", null)).thenReturn(null);

        // Act & Assert
        assertThrows(ServiceException.class, () -> service.plan("fd_9", "u1"));
        verify(migrationRepository, never()).deletePendingByFormKey(anyString());
    }

    @Test
    void plan_noDrift_returnsEmptyAndClearsStalePending() {
        // Arrange
        when(tableMetaService.resolve("fd_1", null)).thenReturn(metaOf(oldColumn()));
        when(jdbcTemplate.queryForList(
                "SELECT form_version FROM form_design_content WHERE form_id = ? AND del_flag = 0 "
                        + "ORDER BY form_version DESC LIMIT 1", Integer.class, 1)).thenReturn(List.of(1));
        when(schemaParser.parseFromFormDesign(1, 1)).thenReturn(schemaOf(sameNameField()));

        // Act
        List<Map<String, Object>> view = service.plan("fd_1", "u1");

        // Assert
        assertTrue(view.isEmpty());
        verify(migrationRepository).deletePendingByFormKey("fd_1");
        verify(migrationRepository, never()).insert(any());
    }

    /** 同名同类型 → 零漂移 */
    private static FormSchema.FieldSchema sameNameField() {
        FormSchema.FieldSchema f = new FormSchema.FieldSchema();
        f.setFieldName("name");
        f.setTitle("名称");
        f.setWidgetType("input");
        f.setDbType("VARCHAR");
        f.setDbLength(255);
        f.setDbDecimal(0);
        f.setNullable(1);
        return f;
    }

    @Test
    void plan_hasRename_persistsPendingAndReturnsView() {
        // Arrange：名变（name→title）、标题同、类型同 → 判定改名
        when(tableMetaService.resolve("fd_1", null)).thenReturn(metaOf(oldColumn()));
        when(jdbcTemplate.queryForList(
                "SELECT form_version FROM form_design_content WHERE form_id = ? AND del_flag = 0 "
                        + "ORDER BY form_version DESC LIMIT 1", Integer.class, 1)).thenReturn(List.of(1));
        when(schemaParser.parseFromFormDesign(1, 1)).thenReturn(schemaOf(renamedField()));

        // Act
        List<Map<String, Object>> view = service.plan("fd_1", "u1");

        // Assert
        assertEquals(1, view.size());
        Map<String, Object> item = view.get(0);
        assertEquals("rename", item.get("changeKind"));
        assertEquals("name", item.get("oldField"));
        assertEquals("title", item.get("newField"));
        assertEquals("pending", item.get("status"));
        assertNotNull(item.get("id"));
        // 旧 pending 作废 + 新记录落库各一次
        verify(migrationRepository).deletePendingByFormKey("fd_1");
        verify(migrationRepository).insert(any(AvueFieldMigration.class));
    }

    @Test
    void plan_hasDropAndType_changeKindsPreserved() {
        // Arrange：一列消失（drop=city）、一列类型变化（type=age）
        when(tableMetaService.resolve("fd_1", null)).thenReturn(metaOf(oldColumn(), ageColumn(), cityColumn()));
        FormSchema.FieldSchema ageNew = sameNameField();
        ageNew.setFieldName("age");
        ageNew.setTitle("年龄");
        ageNew.setDbType("NUMERIC");
        ageNew.setDbLength(18);
        ageNew.setDbDecimal(4);
        when(jdbcTemplate.queryForList(
                "SELECT form_version FROM form_design_content WHERE form_id = ? AND del_flag = 0 "
                        + "ORDER BY form_version DESC LIMIT 1", Integer.class, 1)).thenReturn(List.of(1));
        when(schemaParser.parseFromFormDesign(1, 1)).thenReturn(schemaOf(sameNameField(), ageNew));

        // Act
        List<Map<String, Object>> view = service.plan("fd_1", "u1");
        // Assert：与物理列登记顺序一致 —— age 类型变化在前、city 整列消失在后
        assertEquals(2, view.size());
        Map<String, Object> type = view.get(0);
        assertEquals("type", type.get("changeKind"));
        assertEquals("age", type.get("oldField"));
        assertEquals("SMALLINT", type.get("oldType"));
        assertEquals("NUMERIC(18,4)", type.get("newType"));
        Map<String, Object> drop = view.get(1);
        assertEquals("drop", drop.get("changeKind"));
        assertEquals("city", drop.get("oldField"));
    }

    /** 设计态里已删除的一列（物理表仍登记） */
    private static FrmFieldMetaPO ageColumn() {
        FrmFieldMetaPO m = new FrmFieldMetaPO();
        m.setId(101L);
        m.setTableId(2L);
        m.setFieldName("age");
        m.setDbColumn("f_age");
        m.setDbType("SMALLINT");
        m.setDbLength(null);
        m.setDbDecimal(null);
        m.setNullable((short) 1);
        m.setDbComment("年龄");
        m.setOrdinal(2);
        m.setWidgetType("number");
        return m;
    }

    /** 设计态里已删除的一列（物理表仍登记） */
    private static FrmFieldMetaPO cityColumn() {
        FrmFieldMetaPO m = new FrmFieldMetaPO();
        m.setId(102L);
        m.setTableId(2L);
        m.setFieldName("city");
        m.setDbColumn("f_city");
        m.setDbType("VARCHAR");
        m.setDbLength(100);
        m.setDbDecimal(0);
        m.setNullable((short) 1);
        m.setDbComment("城市");
        m.setOrdinal(3);
        m.setWidgetType("input");
        return m;
    }

    // ===================== execute =====================

    @Test
    void execute_unknownId_throws() {
        // Arrange
        when(migrationRepository.selectById(999L)).thenReturn(null);

        // Act & Assert
        assertThrows(ServiceException.class, () -> service.execute(999L, "u1"));
    }

    @Test
    void execute_notPending_throws() {
        // Arrange
        AvueFieldMigration done = pending(1L);
        done.setStatus(AvueFieldMigrationService.STATUS_DONE);
        when(migrationRepository.selectById(1L)).thenReturn(done);

        // Act & Assert
        assertThrows(ServiceException.class, () -> service.execute(1L, "u1"));
        verify(migrationRepository, never()).transition(any(), any(), any(), any(), any());
    }

    @Test
    void execute_casLost_throws() {
        // Arrange：状态已被他人抢占 → transition 0 行
        AvueFieldMigration pending = pending(1L);
        when(migrationRepository.selectById(1L)).thenReturn(pending);
        when(migrationRepository.transition(eq(1L), eq(AvueFieldMigrationService.STATUS_PENDING),
                eq(AvueFieldMigrationService.STATUS_DONE), eq("u1"), any())).thenReturn(false);

        // Act & Assert
        assertThrows(ServiceException.class, () -> service.execute(1L, "u1"));
        verify(jdbcTemplate, never()).execute(anyString());
    }

    @Test
    void execute_success_runsForwardSqlAndRefreshesCache() {
        // Arrange
        AvueFieldMigration pending = pending(1L);
        pending.setForwardSql("ALTER TABLE \"fe_frm_demo_v1\" ADD COLUMN \"f_title\" VARCHAR(255) DEFAULT NULL");
        AvueFieldMigration done = pending(1L);
        done.setStatus(AvueFieldMigrationService.STATUS_DONE);
        when(migrationRepository.selectById(1L)).thenReturn(pending, done);
        when(migrationRepository.transition(eq(1L), eq(AvueFieldMigrationService.STATUS_PENDING),
                eq(AvueFieldMigrationService.STATUS_DONE), eq("u1"), any())).thenReturn(true);

        // Act
        Map<String, Object> view = service.execute(1L, "u1");

        // Assert
        assertEquals("done", view.get("status"));
        verify(jdbcTemplate).execute(pending.getForwardSql());
        // DDL 缓存必须失效：否则数据执行器还按旧列白名单拼 SQL
        verify(tableManager).refreshCache();
    }

    // ===================== rollback =====================

    @Test
    void rollback_notDone_throws() {
        // Arrange
        AvueFieldMigration pending = pending(1L);
        when(migrationRepository.selectById(1L)).thenReturn(pending);

        // Act & Assert
        assertThrows(ServiceException.class, () -> service.rollback(1L, "u1"));
        verify(migrationRepository, never()).transition(any(), any(), any(), any(), any());
    }

    @Test
    void rollback_success_runsRollbackSqlAndRefreshesCache() {
        // Arrange
        AvueFieldMigration done = pending(1L);
        done.setStatus(AvueFieldMigrationService.STATUS_DONE);
        done.setRollbackSql("ALTER TABLE \"fe_frm_demo_v1\" DROP COLUMN IF EXISTS \"f_title\"");
        AvueFieldMigration rolledBack = pending(1L);
        rolledBack.setStatus(AvueFieldMigrationService.STATUS_ROLLED_BACK);
        when(migrationRepository.selectById(1L)).thenReturn(done, rolledBack);
        when(migrationRepository.transition(eq(1L), eq(AvueFieldMigrationService.STATUS_DONE),
                eq(AvueFieldMigrationService.STATUS_ROLLED_BACK), eq("u1"), any())).thenReturn(true);

        // Act
        Map<String, Object> view = service.rollback(1L, "u1");

        // Assert
        assertEquals("rolled_back", view.get("status"));
        verify(jdbcTemplate).execute(done.getRollbackSql());
        verify(tableManager).refreshCache();
    }

    // ===================== history =====================

    @Test
    void history_returnsRecordsInOrder() {
        // Arrange
        AvueFieldMigration done = pending(1L);
        done.setStatus(AvueFieldMigrationService.STATUS_DONE);
        when(migrationRepository.selectByFormKey("fd_1")).thenReturn(List.of(done));

        // Act
        List<Map<String, Object>> list = service.history("fd_1");

        // Assert
        assertEquals(1, list.size());
        assertEquals("rename", list.get(0).get("changeKind"));
        // 列表不带脚本正文：审计追溯钻详情，脚本不该泄到列表
        assertTrue(!list.get(0).containsKey("forwardSql"));
    }

    /** 一条 rename pending 记录 */
    private static AvueFieldMigration pending(Long id) {
        return new AvueFieldMigration()
                .setId(id)
                .setFormKey("fd_1")
                .setTableId(2L)
                .setTableName("fe_frm_demo_v1")
                .setFormVersion(1)
                .setChangeKind(AvueFieldDiff.KIND_RENAME)
                .setOldField("name")
                .setNewField("title")
                .setOldColumn("f_name")
                .setNewColumn("f_title")
                .setOldType("VARCHAR(255)")
                .setNewType("VARCHAR(255)")
                .setStatus(AvueFieldMigrationService.STATUS_PENDING)
                .setCreateBy("u1")
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0");
    }
}