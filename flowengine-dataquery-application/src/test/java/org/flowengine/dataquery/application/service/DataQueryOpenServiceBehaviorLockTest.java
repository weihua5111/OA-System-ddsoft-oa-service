package org.flowengine.dataquery.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.application.dto.OpenConfigVO;
import org.flowengine.dataquery.application.dto.QueryResultVO;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.entity.DataQueryConfig;
import org.flowengine.dataquery.domain.entity.DataQueryLog;
import org.flowengine.dataquery.domain.entity.DataQueryRow;
import org.flowengine.dataquery.domain.ports.DataQueryLogRepository;
import org.flowengine.dataquery.domain.ports.DataQueryRepository;
import org.flowengine.dataquery.domain.ports.DataQueryRowRepository;
import org.flowengine.dataquery.domain.ports.DataQueryUsageRepository;
import org.flowengine.dataquery.domain.ports.QueryRateLimiter;
import org.flowengine.dataquery.domain.value.ColumnDef;
import org.flowengine.dataquery.domain.value.QueryCondition;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 公开查询页应用服务行为锁定测试（重构前先写先绿，dataquery 域首批测试）。
 *
 * <p>锁定免登录查询的<b>当前</b>行为：拒绝路径的异常文案、业务码与抛出顺序
 * （停用 → 过期 → 需登录 → 限频 → 条件校验），每条拒绝路径都必须留日志；
 * 条件全覆盖才查、有命中才扣次数、500 行截断、剩余次数口径、
 * 主体判定（登录用户优先，匿名按 IP，空 IP 落 0.0.0.0）。
 * 规则搬进实体后本文件一行不改，仍须全绿。
 *
 * <p>安全闸门一律锁住不「优化」：单条件 500 字符上限（先于条件归一化）、
 * 日志条件截断、match_key 归一化口径（trim+小写+不可见分隔符）、
 * 注入串只作等值文本不参与 SQL 拼接。日志写失败不得盖住业务结果。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class DataQueryOpenServiceBehaviorLockTest {

    private static final Long QUERY_ID = 9L;
    private static final String CODE = "abc12345";
    private static final String IP = "1.2.3.4";

    @Mock
    private DataQueryRepository configRepository;
    @Mock
    private DataQueryRowRepository rowRepository;
    @Mock
    private DataQueryUsageRepository usageRepository;
    @Mock
    private DataQueryLogRepository logRepository;
    @Mock
    private QueryRateLimiter queryRateLimiter;

    private DataQueryOpenService service() {
        return new DataQueryOpenService(configRepository, rowRepository, usageRepository,
                logRepository, queryRateLimiter);
    }

    private DataQueryConfig config() {
        DataQueryConfig config = new DataQueryConfig();
        config.setId(QUERY_ID)
                .setSysName("员工查询")
                .setStatus(DataQueryCodes.STATUS_ENABLED)
                .setAnonymousFlag(DataQueryCodes.ANONYMOUS_ON)
                .setQueryLimit(5)
                .setAccessCode(CODE)
                .setQueryColumns(new ArrayList<>(List.of(ColumnDef.of(0, "姓名"))))
                .setResultColumns(new ArrayList<>(List.of(ColumnDef.of(1, "工号"))));
        return config;
    }

    private void stubLoad(DataQueryConfig config) {
        when(configRepository.selectByAccessCode(CODE)).thenReturn(config);
    }

    private static List<QueryCondition> conditions(String value) {
        return List.of(new QueryCondition(0, value));
    }

    private static DataQueryRow row(String name, String no) {
        return new DataQueryRow().setQueryId(QUERY_ID)
                .setVals(new LinkedHashMap<>(Map.of("0", name, "1", no)));
    }

    private static ServiceException expectServiceException(Runnable call) {
        return assertThrows(ServiceException.class, call::run);
    }

    private DataQueryLog capturedLog() {
        ArgumentCaptor<DataQueryLog> captor = ArgumentCaptor.forClass(DataQueryLog.class);
        verify(logRepository).insert(captor.capture());
        return captor.getValue();
    }

    // ==================== 首屏配置 ====================

    @Test
    void 首屏_空短码文案() {
        assertEquals("查询链接无效", expectServiceException(() -> service().config(null, null, IP)).getMessage());
        assertEquals("查询链接无效", expectServiceException(() -> service().config("  ", null, IP)).getMessage());
        verifyNoInteractions(configRepository);
    }

    @Test
    void 首屏_短码trim后查找_不存在文案() {
        when(configRepository.selectByAccessCode(CODE)).thenReturn(null);
        ServiceException e = expectServiceException(() -> service().config(" " + CODE + " ", null, IP));
        assertEquals("查询系统不存在或已删除", e.getMessage());
        assertEquals(DataQueryCodes.BAD_REQUEST, e.getCode());
    }

    @Test
    void 首屏_停用过期需登录以标记返回不抛异常() {
        DataQueryConfig config = config()
                .setStatus(DataQueryCodes.STATUS_DISABLED)
                .setAnonymousFlag(DataQueryCodes.ANONYMOUS_OFF)
                .setDeadline(LocalDateTime.now().minusDays(1));
        stubLoad(config);
        when(usageRepository.getUsedCount(QUERY_ID, "ip", IP)).thenReturn(0);
        OpenConfigVO vo = service().config(CODE, null, IP);
        assertFalse(vo.enabled());
        assertTrue(vo.expired());
        assertTrue(vo.needLogin());
        assertEquals("员工查询", vo.sysName());
        assertEquals("姓名", vo.queryColumns().get(0).name());
    }

    @Test
    void 首屏_不限次数剩余为null() {
        stubLoad(config().setQueryLimit(0));
        OpenConfigVO vo = service().config(CODE, null, IP);
        assertNull(vo.remaining());
        verify(usageRepository, never()).getUsedCount(any(), any(), any());
    }

    @Test
    void 首屏_剩余次数按主体计算_用尽钳到0() {
        stubLoad(config());
        when(usageRepository.getUsedCount(QUERY_ID, "user", "7")).thenReturn(2);
        assertEquals(3, service().config(CODE, 7L, IP).remaining());
        when(usageRepository.getUsedCount(QUERY_ID, "user", "7")).thenReturn(9);
        assertEquals(0, service().config(CODE, 7L, IP).remaining());
    }

    @Test
    void 首屏_匿名空IP落默认地址() {
        stubLoad(config());
        when(usageRepository.getUsedCount(QUERY_ID, "ip", "0.0.0.0")).thenReturn(1);
        assertEquals(4, service().config(CODE, null, " ").remaining());
    }

    // ==================== 拒绝路径与顺序 ====================

    @Test
    void 查询_停用拒绝并留日志() {
        stubLoad(config().setStatus(DataQueryCodes.STATUS_DISABLED));
        ServiceException e = expectServiceException(() -> service().query(CODE, conditions("张三"), null, IP));
        assertEquals("该系统已停用", e.getMessage());
        assertEquals(DataQueryCodes.DISABLED, e.getCode());
        DataQueryLog log = capturedLog();
        assertEquals(DataQueryCodes.OUTCOME_DISABLED, log.getOutcome());
        assertEquals(0, log.getResultCount());
        assertEquals("0", log.getDeducted());
        assertEquals("ip", log.getSubjectType());
        assertEquals(IP, log.getSubjectKey());
    }

    @Test
    void 查询_停用先于过期() {
        stubLoad(config().setStatus(DataQueryCodes.STATUS_DISABLED).setDeadline(LocalDateTime.now().minusDays(1)));
        ServiceException e = expectServiceException(() -> service().query(CODE, conditions("张三"), null, IP));
        assertEquals(DataQueryCodes.DISABLED, e.getCode());
        assertEquals(DataQueryCodes.OUTCOME_DISABLED, capturedLog().getOutcome());
    }

    @Test
    void 查询_过期拒绝并留日志() {
        stubLoad(config().setDeadline(LocalDateTime.now().minusDays(1)));
        ServiceException e = expectServiceException(() -> service().query(CODE, conditions("张三"), null, IP));
        assertEquals("已过查询截止时间", e.getMessage());
        assertEquals(DataQueryCodes.EXPIRED, e.getCode());
        assertEquals(DataQueryCodes.OUTCOME_EXPIRED, capturedLog().getOutcome());
    }

    @Test
    void 查询_需登录拒绝并留日志() {
        stubLoad(config().setAnonymousFlag(DataQueryCodes.ANONYMOUS_OFF));
        ServiceException e = expectServiceException(() -> service().query(CODE, conditions("张三"), null, IP));
        assertEquals("该系统需要登录后才能查询", e.getMessage());
        assertEquals(DataQueryCodes.LOGIN_REQUIRED, e.getCode());
        assertEquals(DataQueryCodes.OUTCOME_LOGIN_REQUIRED, capturedLog().getOutcome());
    }

    @Test
    void 查询_匿名限频拒绝并留日志() {
        stubLoad(config());
        when(queryRateLimiter.allow(IP)).thenReturn(false);
        ServiceException e = expectServiceException(() -> service().query(CODE, conditions("张三"), null, IP));
        assertEquals("操作过于频繁，请稍后再试", e.getMessage());
        assertEquals(DataQueryCodes.TOO_FREQUENT, e.getCode());
        assertEquals(DataQueryCodes.OUTCOME_TOO_FREQUENT, capturedLog().getOutcome());
    }

    @Test
    void 查询_登录用户不受匿名限频() {
        stubLoad(config().setQueryLimit(0));
        when(rowRepository.selectByMatchKey(eq(QUERY_ID), any(), anyInt())).thenReturn(List.of());
        service().query(CODE, conditions("张三"), 7L, IP);
        verifyNoInteractions(queryRateLimiter);
    }

    @Test
    void 查询_超长条件先于条件归一化() {
        stubLoad(config());
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        // 条件既超长又缺列时，先报超长而不是缺列
        List<QueryCondition> bad = List.of(new QueryCondition(99, "x".repeat(501)));
        ServiceException e = expectServiceException(() -> service().query(CODE, bad, null, IP));
        assertEquals("查询条件内容过长（单个条件最多 500 个字符）", e.getMessage());
        assertEquals(DataQueryCodes.BAD_REQUEST, e.getCode());
        DataQueryLog log = capturedLog();
        assertEquals(DataQueryCodes.OUTCOME_BAD_REQUEST, log.getOutcome());
        // 日志里的超长值截断到 500
        assertEquals(500, log.getConditions().get(0).getValue().length());
    }

    @Test
    void 查询_500字符条件放行() {
        stubLoad(config().setQueryLimit(0));
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(eq(QUERY_ID), any(), anyInt())).thenReturn(List.of());
        service().query(CODE, conditions("x".repeat(500)), null, IP);
        assertEquals(DataQueryCodes.OUTCOME_NO_MATCH, capturedLog().getOutcome());
    }

    @Test
    void 查询_条件缺失文案含列名与字母() {
        stubLoad(config());
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        ServiceException e = expectServiceException(() -> service().query(CODE, List.of(), null, IP));
        assertEquals("请填写全部查询条件", e.getMessage());
        assertEquals(DataQueryCodes.OUTCOME_BAD_REQUEST, capturedLog().getOutcome());
    }

    @Test
    void 查询_缺列拒绝文案逐字() {
        stubLoad(config());
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        ServiceException e = expectServiceException(() ->
                service().query(CODE, List.of(new QueryCondition(0, "  ")), null, IP));
        assertEquals("请填写全部查询条件，缺少：姓名(A)", e.getMessage());
    }

    @Test
    void 查询_条件null同样拒绝并留日志() {
        stubLoad(config());
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        ServiceException e = expectServiceException(() -> service().query(CODE, null, null, IP));
        assertEquals("请填写全部查询条件", e.getMessage());
        assertEquals(DataQueryCodes.OUTCOME_BAD_REQUEST, capturedLog().getOutcome());
    }

    // ==================== 命中与扣次 ====================

    @Test
    void 查询_无命中不扣次数_返回空与剩余() {
        stubLoad(config());
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(List.of());
        when(usageRepository.getUsedCount(QUERY_ID, "ip", IP)).thenReturn(1);
        QueryResultVO vo = service().query(CODE, conditions(" 张三 "), null, IP);
        assertEquals(0, vo.resultCount());
        assertTrue(vo.rows().isEmpty());
        assertFalse(vo.truncated());
        assertEquals(4, vo.remaining());
        assertEquals("工号", vo.resultColumns().get(0).name());
        verify(usageRepository, never()).tryIncrease(any(), any(), any(), anyInt());
        DataQueryLog log = capturedLog();
        assertEquals(DataQueryCodes.OUTCOME_NO_MATCH, log.getOutcome());
        assertEquals("0", log.getDeducted());
        // 日志条件为归一化后的提交值（trim 不转小写）
        assertEquals("张三", log.getConditions().get(0).getValue());
    }

    @Test
    void 查询_命中扣次并按结果列投影() {
        stubLoad(config());
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(List.of(row("张三", "A1")));
        when(usageRepository.tryIncrease(QUERY_ID, "ip", IP, 5)).thenReturn(true);
        when(usageRepository.getUsedCount(QUERY_ID, "ip", IP)).thenReturn(1);
        QueryResultVO vo = service().query(CODE, conditions("张三"), null, IP);
        assertEquals(1, vo.resultCount());
        assertEquals(List.of(List.of("A1")), vo.rows());
        assertEquals(4, vo.remaining());
        verify(usageRepository).ensureRow(QUERY_ID, "ip", IP);
        DataQueryLog log = capturedLog();
        assertEquals(DataQueryCodes.OUTCOME_SUCCESS, log.getOutcome());
        assertEquals(1, log.getResultCount());
        assertEquals("1", log.getDeducted());
    }

    @Test
    void 查询_次数用完拒绝_日志命中数记0() {
        stubLoad(config());
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(List.of(row("张三", "A1")));
        when(usageRepository.tryIncrease(QUERY_ID, "ip", IP, 5)).thenReturn(false);
        ServiceException e = expectServiceException(() -> service().query(CODE, conditions("张三"), null, IP));
        assertEquals("查询次数已用完", e.getMessage());
        assertEquals(DataQueryCodes.LIMIT_EXCEEDED, e.getCode());
        DataQueryLog log = capturedLog();
        assertEquals(DataQueryCodes.OUTCOME_LIMIT_EXCEEDED, log.getOutcome());
        assertEquals(0, log.getResultCount());
        assertEquals("0", log.getDeducted());
    }

    @Test
    void 查询_不限次数不扣次_剩余null() {
        stubLoad(config().setQueryLimit(0));
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(List.of(row("张三", "A1")));
        QueryResultVO vo = service().query(CODE, conditions("张三"), null, IP);
        assertNull(vo.remaining());
        verify(usageRepository, never()).ensureRow(any(), any(), any());
        verify(usageRepository, never()).tryIncrease(any(), any(), any(), anyInt());
        assertEquals("0", capturedLog().getDeducted());
    }

    @Test
    void 查询_超500行截断() {
        stubLoad(config().setQueryLimit(0));
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        List<DataQueryRow> matched = new ArrayList<>();
        for (int i = 0; i < 501; i++) {
            matched.add(row("张三", "A" + i));
        }
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(matched);
        QueryResultVO vo = service().query(CODE, conditions("张三"), null, IP);
        assertTrue(vo.truncated());
        assertEquals(500, vo.resultCount());
        assertEquals(500, vo.rows().size());
    }

    @Test
    void 查询_结果列缺失值落空串() {
        DataQueryConfig config = config().setQueryLimit(0)
                .setResultColumns(new ArrayList<>(List.of(ColumnDef.of(1, "工号"), ColumnDef.of(5, "缺失列"))));
        stubLoad(config);
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(List.of(row("张三", "A1")));
        QueryResultVO vo = service().query(CODE, conditions("张三"), null, IP);
        assertEquals(List.of(List.of("A1", "")), vo.rows());
    }

    @Test
    void 查询_登录用户优先于IP计数() {
        stubLoad(config());
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(List.of(row("张三", "A1")));
        when(usageRepository.tryIncrease(QUERY_ID, "user", "7", 5)).thenReturn(true);
        when(usageRepository.getUsedCount(QUERY_ID, "user", "7")).thenReturn(1);
        service().query(CODE, conditions("张三"), 7L, IP);
        verify(usageRepository).ensureRow(QUERY_ID, "user", "7");
        DataQueryLog log = capturedLog();
        assertEquals("user", log.getSubjectType());
        assertEquals("7", log.getSubjectKey());
    }

    @Test
    void 查询_日志写失败不盖住业务结果() {
        stubLoad(config().setQueryLimit(0));
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(List.of(row("张三", "A1")));
        doThrow(new RuntimeException("db down")).when(logRepository).insert(any());
        QueryResultVO vo = service().query(CODE, conditions("张三"), null, IP);
        assertEquals(1, vo.resultCount());
    }

    // ==================== 归一化与安全边界 ====================

    @Test
    void 查询_match_key按查询列顺序trim转小写() {
        DataQueryConfig config = config().setQueryLimit(0)
                .setQueryColumns(new ArrayList<>(List.of(ColumnDef.of(1, "工号"), ColumnDef.of(0, "姓名"))));
        stubLoad(config);
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(eq(QUERY_ID), any(), anyInt())).thenReturn(List.of());
        service().query(CODE, List.of(new QueryCondition(0, " 张三 "), new QueryCondition(1, " ABC ")), null, IP);
        verify(rowRepository).selectByMatchKey(QUERY_ID, "abc\u0001张三", 501);
    }

    @Test
    void 查询_分隔符防止拼接碰撞() {
        DataQueryConfig config = config().setQueryLimit(0)
                .setQueryColumns(new ArrayList<>(List.of(ColumnDef.of(0, "甲"), ColumnDef.of(1, "乙"))));
        stubLoad(config);
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(eq(QUERY_ID), any(), anyInt())).thenReturn(List.of());
        service().query(CODE, List.of(new QueryCondition(0, "AB"), new QueryCondition(1, "C")), null, IP);
        service().query(CODE, List.of(new QueryCondition(0, "A"), new QueryCondition(1, "BC")), null, IP);
        verify(rowRepository).selectByMatchKey(QUERY_ID, "ab\u0001c", 501);
        verify(rowRepository).selectByMatchKey(QUERY_ID, "a\u0001bc", 501);
    }

    @Test
    void 查询_注入串只作等值文本() {
        stubLoad(config().setQueryLimit(0));
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        String injection = "'; DROP TABLE fe_data_query;--";
        when(rowRepository.selectByMatchKey(eq(QUERY_ID), any(), anyInt())).thenReturn(List.of());
        service().query(CODE, conditions(injection), null, IP);
        verify(rowRepository).selectByMatchKey(QUERY_ID, injection.toLowerCase(), 501);
    }

    @Test
    void 查询_多余条件下标被忽略() {
        stubLoad(config().setQueryLimit(0));
        when(queryRateLimiter.allow(IP)).thenReturn(true);
        when(rowRepository.selectByMatchKey(QUERY_ID, "张三", 501)).thenReturn(List.of());
        service().query(CODE, List.of(new QueryCondition(0, "张三"), new QueryCondition(99, "多余")), null, IP);
        assertEquals(DataQueryCodes.OUTCOME_NO_MATCH, capturedLog().getOutcome());
    }

    @Test
    void 查询_空短码先于一切校验() {
        ServiceException e = expectServiceException(() -> service().query(" ", conditions("张三"), null, IP));
        assertEquals("查询链接无效", e.getMessage());
        verifyNoInteractions(configRepository, rowRepository, usageRepository, logRepository, queryRateLimiter);
    }
}