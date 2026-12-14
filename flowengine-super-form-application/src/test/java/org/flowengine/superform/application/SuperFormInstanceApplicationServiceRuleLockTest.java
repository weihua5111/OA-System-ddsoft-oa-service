package org.flowengine.superform.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.form.application.formdata.FormDataSaveService;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.superform.application.table.SuperFormColumnCache;
import org.flowengine.superform.application.table.SuperFormTableDataService;
import org.flowengine.superform.application.table.SuperFormTableSchemaService;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;
import org.flowengine.superform.domain.model.entity.SuperFormTableDef;
import org.flowengine.superform.domain.repository.SuperFormConfigRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceRecordRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceShareRepository;
import org.flowengine.superform.domain.repository.SuperFormTableDefRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * 超级表单实例应用服务行为锁定（重构前基线，super-form 首批测试）。
 * <p>
 * 意图：把纯规则收进实体之前，先钉死服务层现状——requireConfig 三段校验顺序与文案、
 * 创建缺省（status/delFlag=0、负责人默认创建人、协作人取配置名单、bizKey 前缀）、
 * 标题取值（标题翻译→直写字段ID→三层递归→对象/空白回落配置名）、
 * 修改/删除的权限守卫顺序、详情的开关与标签口径、搜索列白名单、分页钳制。
 * 只 Mock 仓储/登录上下文/跨域服务，不连真实库。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@Tag("local")
class SuperFormInstanceApplicationServiceRuleLockTest {

    @Mock
    private SuperFormConfigRepository superFormConfigRepository;
    @Mock
    private SuperFormInstanceRepository superFormInstanceRepository;
    @Mock
    private SuperFormInstanceRecordRepository superFormInstanceRecordRepository;
    @Mock
    private SuperFormInstanceShareRepository superFormInstanceShareRepository;
    @Mock
    private SuperFormTableDefRepository superFormTableDefRepository;
    @Mock
    private SuperFormTableSchemaService tableSchemaService;
    @Mock
    private SuperFormTableDataService superFormTableDataService;
    @Mock
    private SuperFormColumnCache superFormColumnCache;
    @Mock
    private SuperFormCollaborationService collaborationService;
    @Mock
    private FormDataSaveService formDataSaveService;
    @Mock
    private FormTableManagerService formTableManagerService;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();
    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private SuperFormInstanceApplicationService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class, withSettings().lenient());
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("U1");
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
    }

    private static SuperFormConfig config(Long id) {
        return new SuperFormConfig().setId(id).setConfigName("采购申请").setMainFormId(7).setStatus("0");
    }

    private void stubConfig(SuperFormConfig config) {
        when(superFormConfigRepository.selectById(config.getId())).thenReturn(config);
    }

    /** 主表表单内容（form-create rule JSON）；null 表示查不到 */
    private void stubContent(String json) {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), any(), any()))
                .thenReturn(json == null ? List.of() : List.of(json));
    }

    private void stubSaveSuccess() {
        FormDataSaveService.SaveResult result = new FormDataSaveService.SaveResult();
        result.success = true;
        when(formDataSaveService.saveStandalone(anyString(), eq(1), any(), eq(true), anyString(), anyString()))
                .thenReturn(result);
    }

    private SuperFormInstance stubInstance(Long id) {
        SuperFormInstance instance = new SuperFormInstance().setId(id).setConfigId(1L)
                .setBizKey("superform:" + id).setTitle("标题").setCreateBy("U1").setOwnerId("U1")
                .setCollaboratorIds("U3, U3 , U4");
        when(superFormInstanceRepository.selectById(id)).thenReturn(instance);
        return instance;
    }

    // ==================== requireConfig / insert：校验顺序与文案 ====================

    @Test
    void 新建实例_未选配置先抛错() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.insert(null, Map.of(), null));
        assertEquals("请选择超级表单配置", ex.getMessage());
        verifyNoInteractions(formDataSaveService);
    }

    @Test
    void 新建实例_配置不存在抛错() {
        when(superFormConfigRepository.selectById(1L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.insert(1L, Map.of(), null));
        assertEquals("超级表单配置不存在或已被删除", ex.getMessage());
    }

    @Test
    void 新建实例_配置停用抛错() {
        stubConfig(config(1L).setStatus("1"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.insert(1L, Map.of(), null));
        assertEquals("该超级表单配置已停用，无法创建实例", ex.getMessage());
    }

    @Test
    void 新建实例_未绑主表表单抛错() {
        stubConfig(config(1L).setMainFormId(null));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.insert(1L, Map.of(), null));
        assertEquals("该配置未绑定主表表单，无法创建实例", ex.getMessage());
        verifyNoInteractions(formDataSaveService);
    }

    @Test
    void 新建实例_主表保存失败抛错且不落实例() {
        stubConfig(config(1L));
        FormDataSaveService.SaveResult result = new FormDataSaveService.SaveResult();
        result.success = false;
        result.error = "列不存在";
        when(formDataSaveService.saveStandalone(anyString(), eq(1), any(), eq(true), anyString(), anyString()))
                .thenReturn(result);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.insert(1L, Map.of(), null));
        assertEquals("主表表单数据保存失败：列不存在", ex.getMessage());
        verify(superFormInstanceRepository, never()).insert(any());
    }

    // ==================== insert：创建缺省 ====================

    @Test
    void 新建实例_缺省值与业务键及formKey() {
        stubConfig(config(1L).setDefaultOwner(" U9 ").setDefaultCollaborator("U3,U4"));
        stubSaveSuccess();
        Long id = service.insert(1L, new HashMap<>(), null);
        ArgumentCaptor<SuperFormInstance> captor = ArgumentCaptor.forClass(SuperFormInstance.class);
        verify(superFormInstanceRepository).insert(captor.capture());
        SuperFormInstance saved = captor.getValue();
        assertEquals(id, saved.getId());
        assertEquals("superform:" + id, saved.getBizKey());
        assertEquals(1L, saved.getConfigId());
        assertEquals("0", saved.getStatus());
        assertEquals("0", saved.getDelFlag());
        assertEquals("U9", saved.getOwnerId());
        assertEquals("U3,U4", saved.getCollaboratorIds());
        assertEquals("U1", saved.getCreateBy());
        assertEquals("U1", saved.getUpdateBy());
        assertEquals("采购申请", saved.getTitle());
        verify(formDataSaveService).saveStandalone(eq("fd_7"), eq(1), any(), eq(true), eq("U1"),
                eq("superform:" + id));
    }

    @Test
    void 新建实例_负责人空白默认创建人() {
        stubConfig(config(1L).setDefaultOwner("  "));
        stubSaveSuccess();
        service.insert(1L, new HashMap<>(), null);
        ArgumentCaptor<SuperFormInstance> captor = ArgumentCaptor.forClass(SuperFormInstance.class);
        verify(superFormInstanceRepository).insert(captor.capture());
        assertEquals("U1", captor.getValue().getOwnerId());
    }

    // ==================== insert：标题取值 ====================

    private String insertTitle(SuperFormConfig config, Map<String, Object> data, String contentJson) {
        stubConfig(config);
        stubContent(contentJson);
        stubSaveSuccess();
        org.mockito.Mockito.clearInvocations(superFormInstanceRepository);
        service.insert(config.getId(), data, null);
        ArgumentCaptor<SuperFormInstance> captor = ArgumentCaptor.forClass(SuperFormInstance.class);
        verify(superFormInstanceRepository).insert(captor.capture());
        return captor.getValue().getTitle();
    }

    @Test
    void 标题_按控件标题翻译成字段ID取值并trim() {
        SuperFormConfig config = config(1L).setTitleField("子表单");
        Map<String, Object> data = new HashMap<>();
        data.put("F1", " 空调采购 ");
        assertEquals("空调采购", insertTitle(config, data, "{\"rule\":[{\"field\":\"F1\",\"title\":\"子表单\"}]}"));
    }

    @Test
    void 标题_配置直写字段ID也认() {
        SuperFormConfig config = config(1L).setTitleField("F9");
        Map<String, Object> data = new HashMap<>();
        data.put("F9", "直写");
        assertEquals("直写", insertTitle(config, data, null));
    }

    @Test
    void 标题_嵌套三层内可取值() {
        SuperFormConfig config = config(1L).setTitleField("F1");
        Map<String, Object> data = new HashMap<>();
        data.put("group", Map.of("sub", Map.of("F1", "嵌套值")));
        assertEquals("嵌套值", insertTitle(config, data, null));
    }

    @Test
    void 标题_第三层map内直取为递归边界() {
        SuperFormConfig config = config(1L).setTitleField("F1");
        Map<String, Object> data = new HashMap<>();
        data.put("l1", Map.of("l2", Map.of("l3", Map.of("F1", "边界值"))));
        assertEquals("边界值", insertTitle(config, data, null));
    }

    @Test
    void 标题_超过三层回落配置名() {
        SuperFormConfig config = config(1L).setTitleField("F1");
        Map<String, Object> data = new HashMap<>();
        // 第四层嵌套才触发 depth>3 截断（第三层 map 内直取仍可见）
        data.put("l1", Map.of("l2", Map.of("l3", Map.of("l4", Map.of("F1", "太深")))));
        assertEquals("采购申请", insertTitle(config, data, null));
    }

    @Test
    void 标题_对象值回落配置名() {
        SuperFormConfig config = config(1L).setTitleField("F1");
        Map<String, Object> data = new HashMap<>();
        data.put("F1", Map.of("a", 1));
        assertEquals("采购申请", insertTitle(config, data, null));
    }

    @Test
    void 标题_数值与布尔按toString取值() {
        SuperFormConfig config = config(1L).setTitleField("F1");
        Map<String, Object> num = new HashMap<>();
        num.put("F1", 42);
        assertEquals("42", insertTitle(config, num, null));
        Map<String, Object> bool = new HashMap<>();
        bool.put("F1", true);
        assertEquals("true", insertTitle(config, bool, null));
    }

    @Test
    void 标题_空白值与空数据回落配置名() {
        SuperFormConfig config = config(1L).setTitleField("F1");
        Map<String, Object> blank = new HashMap<>();
        blank.put("F1", "   ");
        assertEquals("采购申请", insertTitle(config, blank, null));
        assertEquals("采购申请", insertTitle(config, new HashMap<>(), null));
        assertEquals("采购申请", insertTitle(config, null, null));
    }

    // ==================== insert：tab 记录与建表 ====================

    @Test
    void 新建实例_tab记录跳过空项并trim() {
        stubConfig(config(1L));
        stubSaveSuccess();
        List<Map<String, String>> records = new ArrayList<>();
        records.add(null);
        Map<String, String> valid = new HashMap<>();
        valid.put("bizType", " task ");
        valid.put("bizId", " 9 ");
        records.add(valid);
        Map<String, String> blankType = new HashMap<>();
        blankType.put("bizType", " ");
        blankType.put("bizId", "1");
        records.add(blankType);
        Map<String, String> noBizId = new HashMap<>();
        noBizId.put("bizType", "goal");
        records.add(noBizId);
        Long id = service.insert(1L, new HashMap<>(), records);
        ArgumentCaptor<List<SuperFormInstanceRecord>> captor = ArgumentCaptor.forClass(List.class);
        verify(superFormInstanceRecordRepository).insertBatch(captor.capture());
        List<SuperFormInstanceRecord> saved = captor.getValue();
        assertEquals(1, saved.size());
        assertEquals("task", saved.get(0).getBizType());
        assertEquals("9", saved.get(0).getBizId());
        assertEquals(id, saved.get(0).getInstanceId());
        assertEquals("U1", saved.get(0).getCreateBy());
        assertEquals("0", saved.get(0).getDelFlag());
    }

    @Test
    void 新建实例_无tab记录不批量插入() {
        stubConfig(config(1L));
        stubSaveSuccess();
        service.insert(1L, new HashMap<>(), null);
        verify(superFormInstanceRecordRepository, never()).insertBatch(anyList());
    }

    @Test
    void 新建实例_绑定表格逐个固化且非法ID跳过() {
        stubConfig(config(1L).setTableId("3,abc, 4"));
        stubSaveSuccess();
        SuperFormTableDef def3 = new SuperFormTableDef().setConfigId(3L).setTableName("fe_sf_tbl_3")
                .setColumnJson("[]");
        SuperFormTableDef def4 = new SuperFormTableDef().setConfigId(4L).setTableName("fe_sf_tbl_4")
                .setColumnJson("[]");
        when(superFormTableDefRepository.selectByConfigId(3L)).thenReturn(def3);
        when(superFormTableDefRepository.selectByConfigId(4L)).thenReturn(def4);
        List<SuperFormTableSchemaService.ColumnDef> cols =
                List.of(new SuperFormTableSchemaService.ColumnDef("f_a", "a", "text", "varchar(255)"));
        when(tableSchemaService.readColumns("[]")).thenReturn(cols);
        service.insert(1L, new HashMap<>(), null);
        verify(tableSchemaService).ensureTable("fe_sf_tbl_3", cols);
        verify(tableSchemaService).ensureTable("fe_sf_tbl_4", cols);
        verify(superFormTableDefRepository, never()).insert(any());
    }

    // ==================== requireTableDef ====================

    @Test
    void 表格定义_首次固化缺省值() {
        List<SuperFormTableSchemaService.ColumnDef> cols =
                List.of(new SuperFormTableSchemaService.ColumnDef("f_a", "a", "text", "varchar(255)"));
        when(superFormTableDefRepository.selectByConfigId(3L)).thenReturn(null);
        when(tableSchemaService.resolveColumns(3L)).thenReturn(cols);
        when(tableSchemaService.tableNameOf(3L)).thenReturn("fe_sf_tbl_3");
        when(tableSchemaService.writeColumns(cols)).thenReturn("[{\"prop\":\"f_a\"}]");
        SuperFormTableDef def = service.requireTableDef(3L);
        ArgumentCaptor<SuperFormTableDef> captor = ArgumentCaptor.forClass(SuperFormTableDef.class);
        verify(superFormTableDefRepository).insert(captor.capture());
        assertEquals("0", captor.getValue().getStatus());
        assertEquals("0", captor.getValue().getDelFlag());
        assertEquals("fe_sf_tbl_3", captor.getValue().getTableName());
        assertEquals("[{\"prop\":\"f_a\"}]", captor.getValue().getColumnJson());
        assertEquals("U1", captor.getValue().getCreateBy());
        assertEquals("U1", captor.getValue().getUpdateBy());
        assertEquals(def, captor.getValue());
        verify(tableSchemaService).ensureTable("fe_sf_tbl_3", cols);
    }

    @Test
    void 表格定义_快照空列不建表() {
        SuperFormTableDef def = new SuperFormTableDef().setConfigId(3L).setTableName("fe_sf_tbl_3")
                .setColumnJson("[]");
        when(superFormTableDefRepository.selectByConfigId(3L)).thenReturn(def);
        when(tableSchemaService.readColumns("[]")).thenReturn(List.of());
        assertEquals(def, service.requireTableDef(3L));
        verify(tableSchemaService, never()).ensureTable(anyString(), anyList());
    }

    // ==================== update ====================

    @Test
    void 修改实例_实例不存在抛错() {
        when(superFormInstanceRepository.selectById(5L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(5L, Map.of()));
        assertEquals("超级表单实例不存在或已被删除", ex.getMessage());
    }

    @Test
    void 修改实例_无编辑权限先抛错且不落数据() {
        SuperFormInstance instance = stubInstance(5L);
        org.mockito.Mockito.doThrow(new ServiceException("只有创建人或负责人可以编辑主表表单"))
                .when(collaborationService).requireEditable(instance);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(5L, Map.of()));
        assertEquals("只有创建人或负责人可以编辑主表表单", ex.getMessage());
        verifyNoInteractions(formDataSaveService);
    }

    @Test
    void 修改实例_配置不存在抛错() {
        stubInstance(5L);
        when(superFormConfigRepository.selectById(1L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(5L, Map.of()));
        assertEquals("实例所属的配置不存在或已被删除", ex.getMessage());
    }

    @Test
    void 修改实例_保存失败抛错() {
        stubInstance(5L);
        stubConfig(config(1L));
        FormDataSaveService.SaveResult result = new FormDataSaveService.SaveResult();
        result.success = false;
        result.error = "表不存在";
        when(formDataSaveService.saveStandalone(anyString(), eq(1), any(), eq(true), anyString(), anyString()))
                .thenReturn(result);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(5L, Map.of()));
        assertEquals("主表表单数据保存失败：表不存在", ex.getMessage());
        verify(superFormInstanceRepository, never()).updateById(any());
    }

    @Test
    void 修改实例_标题重算并记编辑日志() {
        SuperFormInstance instance = stubInstance(5L);
        stubConfig(config(1L).setTitleField("F1"));
        stubSaveSuccess();
        Map<String, Object> data = new HashMap<>();
        data.put("F1", "新标题");
        service.update(5L, data);
        ArgumentCaptor<SuperFormInstance> captor = ArgumentCaptor.forClass(SuperFormInstance.class);
        verify(superFormInstanceRepository).updateById(captor.capture());
        assertEquals("新标题", captor.getValue().getTitle());
        assertEquals("U1", captor.getValue().getUpdateBy());
        verify(collaborationService).writeLog(5L, "update", "main", "5", "新标题", "编辑主表表单");
        verify(formDataSaveService).saveStandalone(eq("fd_7"), eq(1), eq(data), eq(true), eq("U1"),
                eq(instance.getBizKey()));
    }

    // ==================== deleteByIds ====================

    @Test
    void 批量删除_未选择抛错() {
        assertEquals("请选择要删除的实例",
                assertThrows(ServiceException.class, () -> service.deleteByIds(null)).getMessage());
        assertEquals("请选择要删除的实例",
                assertThrows(ServiceException.class, () -> service.deleteByIds(List.of())).getMessage());
    }

    @Test
    void 批量删除_逐个校验权限失败即中断() {
        SuperFormInstance first = stubInstance(5L);
        SuperFormInstance second = stubInstance(6L);
        org.mockito.Mockito.doThrow(new ServiceException("只有创建人或负责人可以分享或修改协作人"))
                .when(collaborationService).requireManageable(second);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.deleteByIds(List.of(5L, 6L)));
        assertEquals("只有创建人或负责人可以分享或修改协作人", ex.getMessage());
        verify(collaborationService).requireManageable(first);
        verify(superFormInstanceRecordRepository, never()).deleteByInstanceIds(anyList());
        verify(superFormInstanceRepository, never()).deleteByIds(anyList());
    }

    @Test
    void 批量删除_先删关联再删实例() {
        stubInstance(5L);
        service.deleteByIds(List.of(5L));
        var order = inOrder(superFormInstanceRecordRepository, superFormInstanceRepository);
        order.verify(superFormInstanceRecordRepository).deleteByInstanceIds(List.of(5L));
        order.verify(superFormInstanceRepository).deleteByIds(List.of(5L));
    }

    // ==================== detail ====================

    @Test
    void 详情_实例不存在抛错() {
        when(superFormInstanceRepository.selectById(5L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(5L));
        assertEquals("超级表单实例不存在或已被删除", ex.getMessage());
    }

    @Test
    void 详情_配置缺失时开关全开且标签为空() {
        stubInstance(5L);
        when(superFormConfigRepository.selectById(1L)).thenReturn(null);
        when(collaborationService.permissions(any())).thenReturn(Map.of("canEdit", true));
        when(collaborationService.shares(5L)).thenReturn(List.of());
        when(superFormInstanceRecordRepository.selectByInstanceId(5L)).thenReturn(List.of());
        Map<String, Object> result = service.detail(5L);
        assertEquals(true, result.get("showTitle"));
        assertEquals(true, result.get("commentEnabled"));
        assertEquals(List.of(), result.get("commentTags"));
        assertEquals(List.of("U3", "U4"), result.get("collaboratorIds"));
        assertEquals(List.of(), result.get("tabs"));
        assertNull(result.get("mainFormContent"));
        assertEquals(Map.of(), result.get("mainFormData"));
        assertEquals("U1", result.get("ownerId"));
        verify(collaborationService).writeLog(5L, "view", "instance", "5", "标题", null);
    }

    @Test
    void 详情_开关为0关闭且标签去空白去重() {
        stubInstance(5L);
        stubConfig(config(1L).setShowTitle("0").setCommentEnabled("0").setCommentTags(" a , b ,, a ")
                .setTableId("3").setBindBusiness("task, goal ,, task"));
        stubContent(null);
        when(collaborationService.permissions(any())).thenReturn(Map.of());
        when(collaborationService.shares(5L)).thenReturn(List.of());
        when(superFormInstanceRecordRepository.selectByInstanceId(5L)).thenReturn(List.of());
        Map<String, Object> result = service.detail(5L);
        assertEquals(false, result.get("showTitle"));
        assertEquals(false, result.get("commentEnabled"));
        assertEquals(List.of("a", "b"), result.get("commentTags"));
        // tabs：表格 tab 在前，业务 tab 不去重（存量口径）
        List<Map<String, Object>> tabs = (List<Map<String, Object>>) result.get("tabs");
        assertEquals(4, tabs.size());
        assertEquals("table", tabs.get(0).get("type"));
        assertEquals("3", tabs.get(0).get("configId"));
        assertEquals("task", tabs.get(1).get("type"));
        assertNull(tabs.get(1).get("configId"));
        assertEquals("goal", tabs.get(2).get("type"));
        assertEquals("task", tabs.get(3).get("type"));
    }

    // ==================== listMeta / refreshColumns ====================

    @Test
    void 列表元数据_配置不存在抛错() {
        when(superFormConfigRepository.selectById(1L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.listMeta(1L));
        assertEquals("超级表单配置不存在或已被删除", ex.getMessage());
    }

    @Test
    void 列表元数据_密码字段剔除且只认物理表真实列() {
        stubConfig(config(1L).setListField("名称,密码,不存在").setSearchField("名称"));
        stubContent("{\"rule\":[{\"field\":\"F1\",\"title\":\"名称\"},"
                + "{\"field\":\"F2\",\"title\":\"密码\",\"type\":\"password\"}]}");
        when(formTableManagerService.getTableName("fd_7", 1)).thenReturn("fe_frm_7");
        when(superFormColumnCache.columnsOf("fe_frm_7")).thenReturn(Set.of("f_F1"));
        Map<String, Object> meta = service.listMeta(1L);
        assertEquals("1", meta.get("configId"));
        assertEquals("采购申请", meta.get("configName"));
        List<Map<String, Object>> columns = (List<Map<String, Object>>) meta.get("columns");
        assertEquals(1, columns.size());
        assertEquals("f_F1", columns.get(0).get("prop"));
        assertEquals("名称", columns.get(0).get("label"));
        assertEquals("text", columns.get(0).get("type"));
        assertEquals(columns, meta.get("searchFields"));
    }

    @Test
    void 列表元数据_未绑主表表单时列为空() {
        stubConfig(config(1L).setMainFormId(null).setListField("名称"));
        Map<String, Object> meta = service.listMeta(1L);
        assertEquals(List.of(), meta.get("columns"));
        assertEquals(List.of(), meta.get("searchFields"));
    }

    @Test
    void 刷新列缓存_配置不存在抛错() {
        when(superFormConfigRepository.selectById(1L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.refreshColumns(1L));
        assertEquals("超级表单配置不存在或已被删除", ex.getMessage());
    }

    @Test
    void 刷新列缓存_主表与绑定表格都失效() {
        stubConfig(config(1L).setTableId("3,abc"));
        stubContent(null);
        when(formTableManagerService.getTableName("fd_7", 1)).thenReturn("fe_frm_7");
        when(superFormColumnCache.columnsOf("fe_frm_7")).thenReturn(Set.of());
        SuperFormTableDef def3 = new SuperFormTableDef().setConfigId(3L).setTableName("fe_sf_tbl_3")
                .setColumnJson("[]");
        when(superFormTableDefRepository.selectByConfigId(3L)).thenReturn(def3);
        when(tableSchemaService.readColumns("[]")).thenReturn(List.of());
        service.refreshColumns(1L);
        verify(superFormColumnCache).invalidate("fe_frm_7");
        verify(superFormColumnCache).invalidate("fe_sf_tbl_3");
    }

    // ==================== selectPage ====================

    private PageResult<SuperFormInstance> emptyInstancePage() {
        // M4 super-form 批端口纯化：桩返回 PageResult，钳制断言改捕获 int 入参
        return PageResult.of(List.of(), 0L, 1, 10);
    }

    @Test
    void 分页_参数钳制默认10上限200() {
        when(superFormInstanceRepository.selectPage(anyInt(), anyInt(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(emptyInstancePage());
        service.selectPage(null, null, null, null, null);
        service.selectPage(0, 500, null, null, null);
        service.selectPage(-1, 0, null, null, null);
        ArgumentCaptor<Integer> pageNum = ArgumentCaptor.forClass(Integer.class);
        ArgumentCaptor<Integer> pageSize = ArgumentCaptor.forClass(Integer.class);
        verify(superFormInstanceRepository, org.mockito.Mockito.times(3))
                .selectPage(pageNum.capture(), pageSize.capture(), isNull(), isNull(), isNull(), isNull());
        assertEquals(1, pageNum.getAllValues().get(0).intValue());
        assertEquals(10, pageSize.getAllValues().get(0).intValue());
        assertEquals(1, pageNum.getAllValues().get(1).intValue());
        assertEquals(200, pageSize.getAllValues().get(1).intValue());
        assertEquals(1, pageNum.getAllValues().get(2).intValue());
        assertEquals(10, pageSize.getAllValues().get(2).intValue());
    }

    @Test
    void 分页_shared视图无分享实例返回空页() {
        when(superFormInstanceShareRepository.selectInstanceIdsByUserId("U1")).thenReturn(List.of());
        IPage<Map<String, Object>> result = service.selectPage(1, 10, null, null, null, "shared");
        assertEquals(0L, result.getTotal());
        assertEquals(List.of(), result.getRecords());
        verify(superFormInstanceRepository, never()).selectPage(anyInt(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void 分页_字段搜索白名单外键忽略且值trim() {
        stubConfig(config(1L).setListField("名称").setSearchField("名称"));
        stubContent("{\"rule\":[{\"field\":\"F1\",\"title\":\"名称\"}]}");
        when(formTableManagerService.getTableName("fd_7", 1)).thenReturn("fe_frm_7");
        when(superFormColumnCache.columnsOf("fe_frm_7")).thenReturn(Set.of("f_F1"));
        Map<String, String> params = new LinkedHashMap<>();
        params.put("search_f_F1", " 空调 ");
        params.put("search_f_evil", "x");
        params.put("other", "y");
        params.put("search_f_F2", " ");
        Map<String, Object> row = new HashMap<>();
        row.put("biz_key", "superform:5");
        row.put("f_F1", "空调");
        when(superFormTableDataService.queryRows(eq("fe_frm_7"), eq(List.of("f_F1")), any(), isNull(), eq(1000)))
                .thenReturn(List.of(row));
        SuperFormInstance instance = new SuperFormInstance().setId(5L).setConfigId(1L)
                .setBizKey("superform:5").setTitle("标题");
        when(superFormInstanceRepository.selectPage(anyInt(), anyInt(), eq(1L), isNull(),
                eq(List.of("superform:5")), isNull()))
                .thenReturn(PageResult.of(List.of(instance), 1L, 1, 10));
        IPage<Map<String, Object>> result = service.selectPage(1, 10, 1L, null, params);
        ArgumentCaptor<Map<String, String>> conditions = ArgumentCaptor.forClass(Map.class);
        verify(superFormTableDataService).queryRows(eq("fe_frm_7"), eq(List.of("f_F1")),
                conditions.capture(), isNull(), eq(1000));
        assertEquals(Map.of("f_F1", "空调"), conditions.getValue());
        assertEquals(1, result.getRecords().size());
        Map<String, Object> built = result.getRecords().get(0);
        assertEquals("5", built.get("id"));
        assertEquals("空调", built.get("f_F1"));
        assertEquals("采购申请", built.get("configName"));
        assertEquals("7", built.get("mainFormId"));
    }

    @Test
    void 分页_搜索无命中返回空页() {
        stubConfig(config(1L).setSearchField("名称"));
        stubContent("{\"rule\":[{\"field\":\"F1\",\"title\":\"名称\"}]}");
        when(formTableManagerService.getTableName("fd_7", 1)).thenReturn("fe_frm_7");
        when(superFormColumnCache.columnsOf("fe_frm_7")).thenReturn(Set.of("f_F1"));
        when(superFormTableDataService.queryRows(anyString(), anyList(), any(), isNull(), eq(1000)))
                .thenReturn(List.of());
        IPage<Map<String, Object>> result = service.selectPage(1, 10, 1L, null, Map.of("search_f_F1", "x"));
        assertEquals(0L, result.getTotal());
        assertEquals(List.of(), result.getRecords());
        verify(superFormInstanceRepository, never()).selectPage(anyInt(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void 分页_物理表无列时行只有固定字段() {
        stubConfig(config(1L).setListField("名称"));
        stubContent("{\"rule\":[{\"field\":\"F1\",\"title\":\"名称\"}]}");
        when(formTableManagerService.getTableName("fd_7", 1)).thenReturn("fe_frm_7");
        when(superFormColumnCache.columnsOf("fe_frm_7")).thenReturn(Set.of());
        SuperFormInstance instance = new SuperFormInstance().setId(5L).setConfigId(1L)
                .setBizKey("superform:5").setTitle("标题").setCreateBy("U1");
        when(superFormInstanceRepository.selectPage(anyInt(), anyInt(), eq(1L), isNull(), isNull(), isNull()))
                .thenReturn(PageResult.of(List.of(instance), 1L, 1, 10));
        IPage<Map<String, Object>> result = service.selectPage(1, 10, 1L, null, null);
        Map<String, Object> built = result.getRecords().get(0);
        assertEquals("5", built.get("id"));
        assertEquals("标题", built.get("title"));
        assertTrue(!built.containsKey("f_F1"));
        verify(superFormTableDataService, never()).queryRows(anyString(), anyList(), any(), any(), eq(1000));
    }

    // ==================== 公共解析助手 ====================

    @Test
    void 解析表格ID_去空白跳过非法保序() {
        assertEquals(List.of(3L, 4L), service.parseTableIds(" 3 ,abc,, 4 "));
        assertEquals(List.of(), service.parseTableIds(" "));
        assertEquals(List.of(), service.parseTableIds(null));
    }

    @Test
    void formKey与版本口径() {
        assertEquals("fd_7", service.formKeyOf(7));
        assertEquals(1, service.formVersionOf(7));
        assertEquals(1, service.formVersionOf(null));
    }
}