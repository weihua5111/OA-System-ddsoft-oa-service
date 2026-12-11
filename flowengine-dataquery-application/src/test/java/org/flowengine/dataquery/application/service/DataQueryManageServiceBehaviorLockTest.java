package org.flowengine.dataquery.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.application.cmd.DataQuerySaveCmd;
import org.flowengine.dataquery.application.dto.DataQueryDetailVO;
import org.flowengine.dataquery.application.dto.DataQueryListVO;
import org.flowengine.dataquery.application.dto.PreviewVO;
import org.flowengine.dataquery.application.dto.QueryLogVO;
import org.flowengine.dataquery.domain.common.PageResult;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.entity.DataQueryConfig;
import org.flowengine.dataquery.domain.entity.DataQueryLog;
import org.flowengine.dataquery.domain.entity.DataQueryRow;
import org.flowengine.dataquery.domain.entity.DataQuerySource;
import org.flowengine.dataquery.domain.ports.DataQueryLogRepository;
import org.flowengine.dataquery.domain.ports.DataQueryRepository;
import org.flowengine.dataquery.domain.ports.DataQueryRowRepository;
import org.flowengine.dataquery.domain.ports.DataQuerySourceRepository;
import org.flowengine.dataquery.domain.ports.DataQueryUsageRepository;
import org.flowengine.dataquery.domain.ports.ExcelTableReader;
import org.flowengine.dataquery.domain.value.ColumnDef;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 数据查询管理端应用服务行为锁定测试（重构前先写先绿，dataquery 域首批测试）。
 *
 * <p>服务接 Mockito 仓储桩与表格读取桩，锁定公共入口的<b>当前</b>行为：
 * 异常文案与抛出顺序（表头行先于开始行、状态校验先于 id 解析、表头解析先于行序校验）、
 * 创建/更新缺省值（名称 trim、次数 null 落 0、匿名 null 视为放开）、
 * 乐观锁 412、查询列变更重建 match_key、级联清理范围（日志保留）。
 * 规则搬进实体后本文件一行不改，仍须全绿。
 *
 * <p>安全闸门一律锁住不「优化」：列下标白名单解析（不信任客户端列名）、
 * match_key 600 字符索引上限、数据行 1 万行上限、分页 100 条上限、
 * 短码碰撞重试 20 次上限。看似多余的校验也可能是闸门，原样锁定。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class DataQueryManageServiceBehaviorLockTest {

    private static final Long QUERY_ID = 9L;
    private static final byte[] CONTENT = new byte[]{1, 2, 3};
    private static final String FILE_NAME = "roster.xlsx";

    @Mock
    private DataQueryRepository configRepository;
    @Mock
    private DataQueryRowRepository rowRepository;
    @Mock
    private DataQueryLogRepository logRepository;
    @Mock
    private DataQueryUsageRepository usageRepository;
    @Mock
    private DataQuerySourceRepository sourceRepository;
    @Mock
    private ExcelTableReader excelTableReader;

    private DataQueryManageService service() {
        return new DataQueryManageService(configRepository, rowRepository, logRepository,
                usageRepository, sourceRepository, excelTableReader);
    }

    /** 三行小表：表头 + 两行数据 */
    private static List<List<String>> table() {
        return List.of(
                List.of("姓名", "工号"),
                List.of("张三", "A1"),
                List.of("李四", "A2"));
    }

    private static DataQuerySaveCmd cmd(String id, Integer headerRow, Integer startRow,
                                        List<Integer> resultColumns, List<Integer> queryColumns,
                                        Integer version) {
        return new DataQuerySaveCmd(id, " 员工查询 ", null, null, headerRow, startRow,
                resultColumns, queryColumns, null, null, null, version);
    }

    private static DataQuerySaveCmd createCmd() {
        return cmd(null, 1, 2, List.of(0, 1), List.of(0), null);
    }

    private DataQueryConfig storedConfig() {
        DataQueryConfig config = new DataQueryConfig();
        config.setId(QUERY_ID)
                .setSysName("旧名")
                .setStatus(DataQueryCodes.STATUS_ENABLED)
                .setAnonymousFlag(DataQueryCodes.ANONYMOUS_ON)
                .setHeaderRow(1)
                .setStartRow(2)
                .setColumnNames(new ArrayList<>(List.of(ColumnDef.of(0, "姓名"), ColumnDef.of(1, "工号"))))
                .setResultColumns(new ArrayList<>(List.of(ColumnDef.of(0, "姓名"), ColumnDef.of(1, "工号"))))
                .setQueryColumns(new ArrayList<>(List.of(ColumnDef.of(0, "姓名"))))
                .setQueryLimit(5)
                .setAccessCode("abc12345")
                .setFileName(FILE_NAME)
                .setDataRowCount(2)
                .setVersion(3);
        return config;
    }

    private void stubFindStored() {
        when(configRepository.selectById(QUERY_ID)).thenReturn(storedConfig());
    }

    private void stubReader(List<List<String>> rows) {
        when(excelTableReader.readAllRows(any(), eq(FILE_NAME))).thenReturn(rows);
    }

    private static ServiceException expectServiceException(Runnable call) {
        return assertThrows(ServiceException.class, call::run);
    }

    // ==================== 分页与详情 ====================

    @Test
    void 分页_页码与页大小下限钳到1() {
        when(configRepository.selectPage(1, 1, "kw")).thenReturn(PageResult.empty(1, 1));
        PageResult<DataQueryListVO> result = service().page(0, -5, "kw");
        verify(configRepository).selectPage(1, 1, "kw");
        assertEquals(1, result.getPageNum());
        assertEquals(1, result.getPageSize());
    }

    @Test
    void 分页_页大小上限钳到100() {
        when(configRepository.selectPage(2, 100, null)).thenReturn(PageResult.empty(2, 100));
        PageResult<DataQueryListVO> result = service().page(2, 100000, null);
        verify(configRepository).selectPage(2, 100, null);
        assertEquals(100, result.getPageSize());
    }

    @Test
    void 分页_列表行全字段映射() {
        DataQueryConfig config = storedConfig().setCreateBy("admin").setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(configRepository.selectPage(1, 10, null)).thenReturn(PageResult.of(List.of(config), 1, 1, 10));
        PageResult<DataQueryListVO> result = service().page(1, 10, null);
        DataQueryListVO vo = result.getRows().get(0);
        assertEquals("9", vo.id());
        assertEquals("旧名", vo.sysName());
        assertEquals("1", vo.status());
        assertEquals(2, vo.dataRowCount());
        assertEquals("admin", vo.createBy());
        assertEquals(1, result.getTotal());
    }

    @Test
    void 详情_id缺失与非法的文案() {
        assertEquals("缺少 id 参数", expectServiceException(() -> service().detail(null)).getMessage());
        assertEquals("id 参数不合法：abc", expectServiceException(() -> service().detail("abc")).getMessage());
    }

    @Test
    void 详情_不存在文案与业务码() {
        when(configRepository.selectById(QUERY_ID)).thenReturn(null);
        ServiceException e = expectServiceException(() -> service().detail("9"));
        assertEquals("查询系统不存在或已删除", e.getMessage());
        assertEquals(DataQueryCodes.BAD_REQUEST, e.getCode());
    }

    @Test
    void 详情_全字段映射与原文件标记() {
        stubFindStored();
        when(sourceRepository.exists(QUERY_ID)).thenReturn(true);
        DataQueryDetailVO vo = service().detail("9");
        assertEquals("9", vo.id());
        assertEquals("旧名", vo.sysName());
        assertEquals(1, vo.headerRow());
        assertEquals(2, vo.startRow());
        assertEquals("姓名", vo.resultColumns().get(0).name());
        assertEquals("A", vo.queryColumns().get(0).letter());
        assertEquals(2, vo.columnNames().size());
        assertEquals(5, vo.queryLimit());
        assertTrue(vo.anonymous());
        assertTrue(vo.hasSourceFile());
        assertEquals("abc12345", vo.accessCode());
        assertEquals(3, vo.version());
    }

    // ==================== 预览 ====================

    @Test
    void 预览_缺表头行先于缺开始行() {
        ServiceException e = expectServiceException(() -> service().preview(CONTENT, FILE_NAME, null, null));
        assertEquals("请填写表头行", e.getMessage());
        assertEquals(DataQueryCodes.BAD_REQUEST, e.getCode());
        verifyNoInteractions(excelTableReader);
    }

    @Test
    void 预览_缺开始行() {
        ServiceException e = expectServiceException(() -> service().preview(CONTENT, FILE_NAME, 1, null));
        assertEquals("请填写开始行", e.getMessage());
        verifyNoInteractions(excelTableReader);
    }

    @Test
    void 预览_表头解析先于开始行顺序校验() {
        stubReader(table());
        // 表头行超出表格范围时先报表头错误，而不是「开始行必须大于表头行」
        ServiceException e = expectServiceException(() -> service().preview(CONTENT, FILE_NAME, 5, 1));
        assertEquals("表头行（第 5 行）超出表格范围，表格共 3 行", e.getMessage());
    }

    @Test
    void 预览_开始行必须大于表头行文案() {
        stubReader(table());
        ServiceException e = expectServiceException(() -> service().preview(CONTENT, FILE_NAME, 2, 2));
        assertEquals("开始行必须大于表头行（表头行 2，开始行 2）", e.getMessage());
    }

    @Test
    void 预览_无数据行文案() {
        stubReader(List.of(List.of("姓名", "工号"), List.of("", "")));
        ServiceException e = expectServiceException(() -> service().preview(CONTENT, FILE_NAME, 1, 2));
        assertEquals("自第 2 行起没有读到任何数据", e.getMessage());
    }

    @Test
    void 预览_成功返回列名行数与样例_跳过全空行() {
        List<List<String>> rows = List.of(
                List.of("姓名", "工号"),
                List.of("张三", "A1"),
                List.of("", ""),
                List.of("李四", "A2"),
                List.of("王五", "A3"),
                List.of("赵六", "A4"));
        stubReader(rows);
        PreviewVO vo = service().preview(CONTENT, FILE_NAME, 1, 2);
        assertEquals(2, vo.columns().size());
        assertEquals("姓名", vo.columns().get(0).name());
        assertEquals("A", vo.columns().get(0).letter());
        assertEquals(4, vo.totalRows());
        // 样例上限 3 行，全空行不占样例
        assertEquals(List.of(List.of("张三", "A1"), List.of("李四", "A2"), List.of("王五", "A3")), vo.sampleRows());
    }

    @Test
    void 按原表预览_原文件未留存文案() {
        stubFindStored();
        when(sourceRepository.selectByQueryId(QUERY_ID)).thenReturn(null);
        ServiceException e = expectServiceException(() -> service().previewSource("9", 1, 2));
        assertEquals("原表格文件未留存，无法重新解析；请重新上传表格", e.getMessage());
    }

    @Test
    void 按原表预览_空内容同样视为未留存() {
        stubFindStored();
        when(sourceRepository.selectByQueryId(QUERY_ID))
                .thenReturn(new DataQuerySource().setQueryId(QUERY_ID).setFileName(FILE_NAME).setContent(new byte[0]));
        ServiceException e = expectServiceException(() -> service().previewSource("9", 1, 2));
        assertEquals("原表格文件未留存，无法重新解析；请重新上传表格", e.getMessage());
    }

    @Test
    void 按原表预览_用留存文件按新口径解析() {
        stubFindStored();
        when(sourceRepository.selectByQueryId(QUERY_ID))
                .thenReturn(new DataQuerySource().setQueryId(QUERY_ID).setFileName(FILE_NAME).setContent(CONTENT));
        stubReader(table());
        PreviewVO vo = service().previewSource("9", 1, 2);
        assertEquals(2, vo.totalRows());
        assertEquals("工号", vo.columns().get(1).name());
    }

    @Test
    void 下载原表_返回留存文件() {
        stubFindStored();
        DataQuerySource source = new DataQuerySource().setQueryId(QUERY_ID).setFileName(FILE_NAME).setContent(CONTENT);
        when(sourceRepository.selectByQueryId(QUERY_ID)).thenReturn(source);
        assertEquals(source, service().downloadSource("9"));
    }

    // ==================== 日志与链接 ====================

    @Test
    void 查询日志_先校验配置存在再分页钳制() {
        when(configRepository.selectById(QUERY_ID)).thenReturn(null);
        ServiceException e = expectServiceException(() -> service().logs("9", 0, 100000));
        assertEquals("查询系统不存在或已删除", e.getMessage());
        verifyNoInteractions(logRepository);
    }

    @Test
    void 查询日志_空命中数落0与扣次标记映射() {
        stubFindStored();
        DataQueryLog log = new DataQueryLog().setId(1L).setSubjectType("ip").setSubjectKey("1.2.3.4")
                .setResultCount(null).setDeducted("1").setOutcome("success").setElapsedMs(12).setIp("1.2.3.4");
        when(logRepository.selectPage(QUERY_ID, 1, 100)).thenReturn(PageResult.of(List.of(log), 1, 1, 100));
        PageResult<QueryLogVO> result = service().logs("9", 1, 100000);
        QueryLogVO vo = result.getRows().get(0);
        assertEquals("1", vo.id());
        assertEquals(0, vo.resultCount());
        assertTrue(vo.deducted());
        assertEquals("success", vo.outcome());
        assertEquals(100, result.getPageSize());
    }

    @Test
    void 公开链接_相对路径拼短码() {
        stubFindStored();
        assertEquals("/dq/abc12345", service().openLink("9"));
    }

    // ==================== 创建 ====================

    @Test
    void 创建_未上传文件文案() {
        assertEquals("请上传电子表格",
                expectServiceException(() -> service().create(null, FILE_NAME, createCmd())).getMessage());
        assertEquals("请上传电子表格",
                expectServiceException(() -> service().create(new byte[0], FILE_NAME, createCmd())).getMessage());
        verifyNoInteractions(excelTableReader);
    }

    @Test
    void 创建_缺表头行与开始行合并文案() {
        DataQuerySaveCmd missing = cmd(null, null, 2, List.of(0), List.of(0), null);
        assertEquals("请填写表头行与开始行",
                expectServiceException(() -> service().create(CONTENT, FILE_NAME, missing)).getMessage());
    }

    @Test
    void 创建_开始行必须大于表头行文案() {
        DataQuerySaveCmd bad = cmd(null, 2, 2, List.of(0), List.of(0), null);
        assertEquals("开始行必须大于表头行（表头行 2，开始行 2）",
                expectServiceException(() -> service().create(CONTENT, FILE_NAME, bad)).getMessage());
        verifyNoInteractions(excelTableReader);
    }

    @Test
    void 创建_列解析先于配置字段校验() {
        stubReader(table());
        // 结果列为空时先报「请至少选择一个结果列」，而不是名称校验
        DataQuerySaveCmd bad = new DataQuerySaveCmd(null, " ", null, null, 1, 2,
                List.of(), List.of(0), null, null, null, null);
        assertEquals("请至少选择一个结果列",
                expectServiceException(() -> service().create(CONTENT, FILE_NAME, bad)).getMessage());
        verify(configRepository, never()).insert(any());
    }

    @Test
    void 创建_名称空白文案() {
        stubReader(table());
        DataQuerySaveCmd bad = new DataQuerySaveCmd(null, "  ", null, null, 1, 2,
                List.of(0), List.of(0), null, null, null, null);
        assertEquals("系统名称不能为空",
                expectServiceException(() -> service().create(CONTENT, FILE_NAME, bad)).getMessage());
    }

    @Test
    void 创建_缺省值与全字段落库() {
        stubReader(table());
        when(configRepository.insert(any())).thenReturn(77L);
        String id = service().create(CONTENT, FILE_NAME, createCmd());
        assertEquals("77", id);

        ArgumentCaptor<DataQueryConfig> captor = ArgumentCaptor.forClass(DataQueryConfig.class);
        verify(configRepository).insert(captor.capture());
        DataQueryConfig saved = captor.getValue();
        assertEquals("员工查询", saved.getSysName());
        assertEquals(0, saved.getQueryLimit());
        // 匿名 null 视为放开（只有显式 false 才关闭）
        assertEquals(DataQueryCodes.ANONYMOUS_ON, saved.getAnonymousFlag());
        assertNull(saved.getDeadline());
        assertEquals(DataQueryCodes.STATUS_ENABLED, saved.getStatus());
        assertEquals("0", saved.getDelFlag());
        assertEquals(1, saved.getVersion());
        assertEquals(2, saved.getDataRowCount());
        assertEquals(FILE_NAME, saved.getFileName());
        assertNull(saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
        assertEquals(8, saved.getAccessCode().length());
        assertTrue(saved.getAccessCode().matches("[ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789]{8}"));
        assertEquals("姓名", saved.getQueryColumns().get(0).getName());
        assertEquals(2, saved.getColumnNames().size());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DataQueryRow>> rowsCaptor = ArgumentCaptor.forClass(List.class);
        verify(rowRepository).batchInsert(rowsCaptor.capture());
        List<DataQueryRow> rows = rowsCaptor.getValue();
        assertEquals(2, rows.size());
        assertEquals(77L, rows.get(0).getQueryId());
        assertEquals(2, rows.get(0).getRowNo());
        assertEquals("张三", rows.get(0).getMatchKey());

        ArgumentCaptor<DataQuerySource> sourceCaptor = ArgumentCaptor.forClass(DataQuerySource.class);
        verify(sourceRepository).save(sourceCaptor.capture());
        assertEquals(77L, sourceCaptor.getValue().getQueryId());
        assertEquals(3L, sourceCaptor.getValue().getFileSize());
        assertEquals(CONTENT, sourceCaptor.getValue().getContent());
    }

    @Test
    void 创建_匿名显式false才关闭() {
        stubReader(table());
        when(configRepository.insert(any())).thenReturn(77L);
        DataQuerySaveCmd off = new DataQuerySaveCmd(null, "名", null, null, 1, 2,
                List.of(0), List.of(0), 5, "2026-11-30 12:00", Boolean.FALSE, null);
        service().create(CONTENT, FILE_NAME, off);
        ArgumentCaptor<DataQueryConfig> captor = ArgumentCaptor.forClass(DataQueryConfig.class);
        verify(configRepository).insert(captor.capture());
        assertEquals(DataQueryCodes.ANONYMOUS_OFF, captor.getValue().getAnonymousFlag());
        assertEquals(5, captor.getValue().getQueryLimit());
        // 精确到分：秒位补到 59
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), captor.getValue().getDeadline());
    }

    @Test
    void 创建_截止时间格式不正确文案() {
        stubReader(table());
        DataQuerySaveCmd bad = new DataQuerySaveCmd(null, "名", null, null, 1, 2,
                List.of(0), List.of(0), null, "2026/11/30", null, null);
        ServiceException e = expectServiceException(() -> service().create(CONTENT, FILE_NAME, bad));
        assertEquals("截止时间格式不正确，请使用「yyyy-MM-dd HH:mm」或日期选择器选择", e.getMessage());
    }

    @Test
    void 创建_短码碰撞20次后失败() {
        stubReader(table());
        when(configRepository.existsAccessCode(anyString())).thenReturn(true);
        ServiceException e = expectServiceException(() -> service().create(CONTENT, FILE_NAME, createCmd()));
        assertEquals("生成公开链接短码失败，请重试", e.getMessage());
        verify(configRepository, times(20)).existsAccessCode(anyString());
        verify(configRepository, never()).insert(any());
    }

    // ==================== 更新 ====================

    @Test
    void 更新_乐观锁版本冲突412() {
        stubFindStored();
        DataQuerySaveCmd conflict = cmd("9", 1, 2, List.of(0), List.of(0), 2);
        ServiceException e = expectServiceException(() -> service().update(null, null, conflict));
        assertEquals("配置已被他人修改，请刷新后重试", e.getMessage());
        assertEquals(412, e.getCode());
        verify(configRepository, never()).update(any());
    }

    @Test
    void 更新_版本null跳过冲突检查() {
        stubFindStored();
        when(configRepository.update(any())).thenReturn(1);
        service().update(null, null, cmd("9", 1, 2, List.of(0, 1), List.of(0), null));
        verify(configRepository).update(any());
    }

    @Test
    void 更新_换表整体替换行数据并覆盖原文件() {
        stubFindStored();
        when(excelTableReader.readAllRows(any(), eq("new.xlsx"))).thenReturn(table());
        when(configRepository.update(any())).thenReturn(1);
        service().update(CONTENT, "new.xlsx", cmd("9", 1, 2, List.of(0, 1), List.of(0), 3));
        verify(rowRepository).deleteByQueryId(QUERY_ID);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DataQueryRow>> rowsCaptor = ArgumentCaptor.forClass(List.class);
        verify(rowRepository).batchInsert(rowsCaptor.capture());
        assertEquals(QUERY_ID, rowsCaptor.getValue().get(0).getQueryId());
        ArgumentCaptor<DataQuerySource> sourceCaptor = ArgumentCaptor.forClass(DataQuerySource.class);
        verify(sourceRepository).save(sourceCaptor.capture());
        assertEquals("new.xlsx", sourceCaptor.getValue().getFileName());
        ArgumentCaptor<DataQueryConfig> captor = ArgumentCaptor.forClass(DataQueryConfig.class);
        verify(configRepository).update(captor.capture());
        assertEquals("new.xlsx", captor.getValue().getFileName());
        assertEquals(2, captor.getValue().getDataRowCount());
        assertNotNull(captor.getValue().getUpdateTime());
    }

    @Test
    void 更新_改表头口径用留存原文件重解析() {
        stubFindStored();
        when(sourceRepository.selectByQueryId(QUERY_ID))
                .thenReturn(new DataQuerySource().setQueryId(QUERY_ID).setFileName(FILE_NAME).setContent(CONTENT));
        List<List<String>> rows = List.of(
                List.of("说明", ""),
                List.of("姓名", "工号"),
                List.of("张三", "A1"));
        stubReader(rows);
        when(configRepository.update(any())).thenReturn(1);
        service().update(null, null, cmd("9", 2, 3, List.of(0, 1), List.of(0), 3));
        verify(rowRepository).deleteByQueryId(QUERY_ID);
        verify(rowRepository).batchInsert(any());
        // 未换文件不覆盖原文件
        verify(sourceRepository, never()).save(any());
        ArgumentCaptor<DataQueryConfig> captor = ArgumentCaptor.forClass(DataQueryConfig.class);
        verify(configRepository).update(captor.capture());
        assertEquals(2, captor.getValue().getHeaderRow());
        assertEquals(3, captor.getValue().getStartRow());
        assertEquals(1, captor.getValue().getDataRowCount());
    }

    @Test
    void 更新_改口径但原文件未留存文案() {
        stubFindStored();
        when(sourceRepository.selectByQueryId(QUERY_ID)).thenReturn(null);
        ServiceException e = expectServiceException(() -> service().update(null, null, cmd("9", 2, 3, List.of(0), List.of(0), 3)));
        assertEquals("原表格文件未留存，无法重新解析；请重新上传表格", e.getMessage());
    }

    @Test
    void 更新_仅改配置时列快照缺失文案() {
        DataQueryConfig config = storedConfig().setColumnNames(new ArrayList<>());
        when(configRepository.selectById(QUERY_ID)).thenReturn(config);
        ServiceException e = expectServiceException(() -> service().update(null, null, cmd("9", 1, 2, List.of(0), List.of(0), 3)));
        assertEquals("原有表格列信息缺失，请重新上传表格", e.getMessage());
    }

    @Test
    void 更新_查询列不变不重建match_key() {
        stubFindStored();
        when(configRepository.update(any())).thenReturn(1);
        service().update(null, null, cmd("9", 1, 2, List.of(1), List.of(0), 3));
        verify(rowRepository, never()).listByQueryId(any());
        verify(rowRepository, never()).deleteByQueryId(any());
        ArgumentCaptor<DataQueryConfig> captor = ArgumentCaptor.forClass(DataQueryConfig.class);
        verify(configRepository).update(captor.capture());
        assertEquals("工号", captor.getValue().getResultColumns().get(0).getName());
    }

    @Test
    void 更新_查询列变更按新顺序重建match_key() {
        stubFindStored();
        DataQueryRow row = new DataQueryRow().setId(1L).setQueryId(QUERY_ID).setRowNo(2)
                .setVals(new LinkedHashMap<>(Map.of("0", "张三", "1", "A1"))).setMatchKey("张三");
        when(rowRepository.listByQueryId(QUERY_ID)).thenReturn(new ArrayList<>(List.of(row)));
        when(configRepository.update(any())).thenReturn(1);
        service().update(null, null, cmd("9", 1, 2, List.of(0, 1), List.of(1), 3));
        verify(rowRepository).deleteByQueryId(QUERY_ID);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DataQueryRow>> rowsCaptor = ArgumentCaptor.forClass(List.class);
        verify(rowRepository).batchInsert(rowsCaptor.capture());
        assertEquals("a1", rowsCaptor.getValue().get(0).getMatchKey());
    }

    @Test
    void 更新_重建match_key超600字符拦截() {
        stubFindStored();
        DataQueryRow row = new DataQueryRow().setId(1L).setQueryId(QUERY_ID).setRowNo(5)
                .setVals(new LinkedHashMap<>(Map.of("0", "张三", "1", "x".repeat(601)))).setMatchKey("张三");
        when(rowRepository.listByQueryId(QUERY_ID)).thenReturn(new ArrayList<>(List.of(row)));
        ServiceException e = expectServiceException(() -> service().update(null, null, cmd("9", 1, 2, List.of(0, 1), List.of(1), 3)));
        assertEquals("原表格第 5 行的查询列取值合计 601 个字符，超过索引上限 600 个字符；请减少查询列或重新上传表格", e.getMessage());
        verify(rowRepository, never()).batchInsert(any());
    }

    @Test
    void 更新_仓储乐观锁未命中412() {
        stubFindStored();
        when(configRepository.update(any())).thenReturn(0);
        ServiceException e = expectServiceException(() -> service().update(null, null, cmd("9", 1, 2, List.of(0, 1), List.of(0), 3)));
        assertEquals("配置已被他人修改，请刷新后重试", e.getMessage());
        assertEquals(412, e.getCode());
    }

    // ==================== 启停与删除 ====================

    @Test
    void 启停_非法状态先于id解析() {
        ServiceException e = expectServiceException(() -> service().changeStatus("not-a-number", "2"));
        assertEquals("启用状态只能是 1（启用）或 0（停用）", e.getMessage());
        verifyNoInteractions(configRepository);
    }

    @Test
    void 启停_成功与未命中文案() {
        stubFindStored();
        when(configRepository.updateStatus(eq(QUERY_ID), eq("0"), any())).thenReturn(1);
        service().changeStatus("9", "0");
        verify(configRepository).updateStatus(eq(QUERY_ID), eq("0"), any());

        when(configRepository.updateStatus(eq(QUERY_ID), eq("1"), any())).thenReturn(0);
        ServiceException e = expectServiceException(() -> service().changeStatus("9", "1"));
        assertEquals("查询系统不存在或已删除", e.getMessage());
    }

    @Test
    void 删除_级联清理行与原文件与计数_日志保留() {
        stubFindStored();
        service().delete("9");
        verify(configRepository).logicDelete(eq(QUERY_ID), any());
        verify(rowRepository).deleteByQueryId(QUERY_ID);
        verify(sourceRepository).deleteByQueryId(QUERY_ID);
        verify(usageRepository).deleteByQueryId(QUERY_ID);
        verifyNoInteractions(logRepository);
    }

    @Test
    void 删除_不存在文案() {
        when(configRepository.selectById(QUERY_ID)).thenReturn(null);
        assertEquals("查询系统不存在或已删除", expectServiceException(() -> service().delete("9")).getMessage());
        verify(configRepository, never()).logicDelete(any(), any());
    }

    // ==================== 安全边界 ====================

    @Test
    void 创建_不信任客户端列名_未知下标拦截() {
        stubReader(table());
        DataQuerySaveCmd bad = cmd(null, 1, 2, List.of(0), List.of(99), null);
        ServiceException e = expectServiceException(() -> service().create(CONTENT, FILE_NAME, bad));
        assertEquals("所选查询列（CV 列）在表格中不存在，请重新上传表格", e.getMessage());
    }

    @Test
    void 创建_数据行超1万行拦截() {
        List<List<String>> big = new ArrayList<>();
        big.add(List.of("姓名"));
        for (int i = 0; i < 10001; i++) {
            big.add(List.of("行" + i));
        }
        stubReader(big);
        ServiceException e = expectServiceException(() -> service().create(CONTENT, FILE_NAME,
                cmd(null, 1, 2, List.of(0), List.of(0), null)));
        assertEquals("自第 2 行起共 10001 行，超过上限 10000 行，请拆分表格后再上传", e.getMessage());
        verify(rowRepository, never()).batchInsert(any());
    }

    @Test
    void 创建_match_key超600字符按行号拦截() {
        List<List<String>> rows = List.of(List.of("姓名"), List.of("x".repeat(601)));
        stubReader(rows);
        ServiceException e = expectServiceException(() -> service().create(CONTENT, FILE_NAME,
                cmd(null, 1, 2, List.of(0), List.of(0), null)));
        assertEquals("表格第 2 行的查询列取值合计 601 个字符，超过索引上限 600 个字符；请减少查询列或缩短该行取值后重新上传",
                e.getMessage());
    }

    @Test
    void 创建_查询列取值含注入串原样归一化不逃逸() {
        // 值经 trim+小写后按等值索引入库，不做任何拼接 SQL；注入串只是普通文本
        String injection = "'; DROP TABLE fe_data_query;--";
        List<List<String>> rows = List.of(List.of("姓名"), List.of(injection));
        stubReader(rows);
        when(configRepository.insert(any())).thenReturn(77L);
        service().create(CONTENT, FILE_NAME, cmd(null, 1, 2, List.of(0), List.of(0), null));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DataQueryRow>> rowsCaptor = ArgumentCaptor.forClass(List.class);
        verify(rowRepository).batchInsert(rowsCaptor.capture());
        assertEquals(injection.toLowerCase(), rowsCaptor.getValue().get(0).getMatchKey());
    }

    @Test
    void 分页_负页码不穿透到仓储() {
        when(configRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 1));
        service().page(Integer.MIN_VALUE, Integer.MIN_VALUE, null);
        verify(configRepository).selectPage(1, 1, null);
    }
}