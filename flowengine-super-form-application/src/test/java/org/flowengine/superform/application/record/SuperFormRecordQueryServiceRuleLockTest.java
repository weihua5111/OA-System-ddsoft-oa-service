package org.flowengine.superform.application.record;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;
import org.flowengine.superform.domain.repository.SuperFormInstanceRecordRepository;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;

import java.sql.ResultSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * 超级表单业务记录统一读取行为锁定（重构前基线）。
 * <p>
 * 意图：钉死安全与分页口径——业务类型白名单文案、bizId 数字化（非数字跳过）、
 * 关键字 LIKE 转义顺序、列过滤白名单（非法数值/白名单外键忽略、FLAG 只认 true）、
 * 分页钳制（limit 1..200、page>=1）、onlyMine 按关联表 create_by 过滤、
 * 未登录 userId=0 的存量语义、JSON 多值列解析与脏数据按空处理。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@Tag("local")
class SuperFormRecordQueryServiceRuleLockTest {

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private SuperFormInstanceRecordRepository recordRepository;

    @InjectMocks
    private SuperFormRecordQueryService service;

    private MockedStatic<LoginHelper> loginHelper;
    private MockedStatic<cn.hutool.extra.spring.SpringUtil> springUtil;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class, withSettings().lenient());
        loginHelper.when(LoginHelper::getUserId).thenReturn(3L);
        // JsonUtils 经 SpringUtils(hutool SpringUtil) 取 ObjectMapper；单测无容器，静态桩补上
        springUtil = mockStatic(cn.hutool.extra.spring.SpringUtil.class, withSettings().lenient());
        springUtil.when(() -> cn.hutool.extra.spring.SpringUtil.getBean(com.fasterxml.jackson.databind.ObjectMapper.class))
                .thenReturn(new com.fasterxml.jackson.databind.ObjectMapper());
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
        springUtil.close();
    }

    private void stubLinks(String... bizIds) {
        List<SuperFormInstanceRecord> links = java.util.Arrays.stream(bizIds)
                .map(id -> new SuperFormInstanceRecord().setInstanceId(5L).setBizType("task")
                        .setBizId(id).setCreateBy("3"))
                .toList();
        when(recordRepository.selectByInstanceAndType(5L, "task")).thenReturn(links);
    }

    private void stubCount(long total) {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(total);
    }

    private void stubRows(List<Map<String, Object>> rows) {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(rows);
    }

    // ==================== 业务类型白名单 ====================

    @Test
    void 业务类型_null与未知类型文案() {
        assertEquals("业务类型不能为空",
                assertThrows(ServiceException.class,
                        () -> service.page(5L, null, 1, 10, null, null)).getMessage());
        assertEquals("不支持的业务类型：evil",
                assertThrows(ServiceException.class,
                        () -> service.page(5L, "evil", 1, 10, null, null)).getMessage());
        verify(recordRepository, never()).selectByInstanceAndType(any(), any());
    }

    // ==================== 空态 ====================

    @Test
    void 空态_无关联记录返回空rows非null() {
        when(recordRepository.selectByInstanceAndType(5L, "task")).thenReturn(List.of());
        Map<String, Object> result = service.page(5L, "task", 1, 10, null, null);
        assertEquals(List.of(), result.get("rows"));
        assertEquals(0L, result.get("total"));
        verify(jdbcTemplate, never()).queryForObject(anyString(), eq(Long.class), any(Object[].class));
    }

    @Test
    void 空态_bizId全非数字跳过() {
        stubLinks("abc", " ");
        Map<String, Object> result = service.page(5L, "task", 1, 10, null, null);
        assertEquals(0L, result.get("total"));
        assertEquals(List.of(), result.get("rows"));
    }

    @Test
    void 空态_count为0或null不再取行() {
        stubLinks("9");
        stubCount(0L);
        Map<String, Object> result = service.page(5L, "task", 1, 10, null, null);
        assertEquals(0L, result.get("total"));
        verify(jdbcTemplate, never()).queryForList(anyString(), any(Object[].class));
    }

    // ==================== 分页钳制与绑定顺序 ====================

    @Test
    void 分页_limit钳制1到200_page最小1() {
        stubLinks("9");
        stubCount(1L);
        stubRows(List.of());
        service.page(5L, "task", 0, 500, null, null);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        Object[] bound = args.getValue();
        assertEquals(200, bound[bound.length - 2]);
        assertEquals(0, bound[bound.length - 1]);
        assertTrue(sql.getValue().endsWith("ORDER BY create_time DESC LIMIT ? OFFSET ?"));
        service.page(5L, "task", 2, 0, null, null);
        ArgumentCaptor<Object[]> args2 = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate, org.mockito.Mockito.times(2)).queryForList(anyString(), args2.capture());
        Object[] second = args2.getAllValues().get(1);
        assertEquals(1, second[second.length - 2]);
        assertEquals(1, second[second.length - 1]);
    }

    @Test
    void 分页_bizId转Long绑定且trim() {
        stubLinks(" 9 ", "abc");
        stubCount(1L);
        stubRows(List.of());
        service.page(5L, "task", 1, 10, null, null);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(anyString(), args.capture());
        assertEquals(9L, args.getValue()[0]);
        assertEquals(10, args.getValue()[1]);
        assertEquals(0, args.getValue()[2]);
    }

    // ==================== 关键字与列过滤 ====================

    @Test
    void 关键字_LIKE转义顺序_反斜杠先于百分号下划线() {
        stubLinks("9");
        stubCount(1L);
        stubRows(List.of());
        service.page(5L, "task", 1, 10, "a%b_c\\d", null);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        // task 两个关键字列各绑一个参数
        assertEquals("%a\\%b\\_c\\\\d%", args.getValue()[1]);
        assertEquals("%a\\%b\\_c\\\\d%", args.getValue()[2]);
        assertTrue(sql.getValue().contains("(title LIKE ? ESCAPE '\\' OR task_no LIKE ? ESCAPE '\\')"));
    }

    @Test
    void 列过滤_白名单与类型口径() {
        stubLinks("9");
        stubCount(1L);
        stubRows(List.of());
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("status", "6");
        filters.put("priority", "abc");
        filters.put("evil", "1");
        filters.put("type", " bug ");
        filters.put("tag", "a%b");
        filters.put("overdueOnly", "TRUE");
        filters.put("blockedOnly", "false");
        filters.put("assigneeId", " ");
        service.page(5L, "task", 1, 10, null, filters);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        String where = sql.getValue();
        assertTrue(where.contains(" AND status = ?"));
        assertTrue(!where.contains("priority = ?"));
        assertTrue(!where.contains("evil"));
        assertTrue(where.contains(" AND type = ?"));
        assertTrue(where.contains(" AND tags LIKE ? ESCAPE '\\'"));
        assertTrue(where.contains("plan_end IS NOT NULL AND plan_end < CURRENT_TIMESTAMP"
                + " AND status NOT IN (6, 8, 9)"));
        assertTrue(!where.contains("risk_level >= 3"));
        assertTrue(!where.contains("owner_id = ?"));
        // 绑定顺序：id、status、type、tag、limit、offset
        Object[] bound = args.getValue();
        assertEquals(9L, bound[0]);
        assertEquals(6L, bound[1]);
        assertEquals("bug", bound[2]);
        assertEquals("%a\\%b%", bound[3]);
        assertEquals(10, bound[4]);
        assertEquals(0, bound[5]);
    }

    @Test
    void 列过滤_非task类型无过滤白名单() {
        when(recordRepository.selectByInstanceAndType(5L, "goal"))
                .thenReturn(List.of(new SuperFormInstanceRecord().setBizId("9").setCreateBy("3")));
        stubCount(1L);
        stubRows(List.of());
        service.page(5L, "goal", 1, 10, null, Map.of("status", "1"));
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(sql.capture(), any(Object[].class));
        assertTrue(!sql.getValue().contains("status = ?"));
        assertTrue(sql.getValue().contains("fe_okr_objective"));
    }

    // ==================== onlyMine ====================

    @Test
    void onlyMine_按关联表createBy过滤() {
        SuperFormInstanceRecord mine = new SuperFormInstanceRecord().setBizId("9").setCreateBy("3");
        SuperFormInstanceRecord others = new SuperFormInstanceRecord().setBizId("10").setCreateBy("4");
        when(recordRepository.selectByInstanceAndType(5L, "task")).thenReturn(List.of(mine, others));
        stubCount(1L);
        stubRows(List.of());
        service.page(5L, "task", 1, 10, null, null, true);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(anyString(), args.capture());
        assertEquals(9L, args.getValue()[0]);
        assertEquals(1, args.getValue().length - 2);
    }

    @Test
    void onlyMine_未登录按0过滤为存量语义() {
        loginHelper.when(LoginHelper::getUserId).thenReturn(null);
        SuperFormInstanceRecord mine = new SuperFormInstanceRecord().setBizId("9").setCreateBy("0");
        SuperFormInstanceRecord others = new SuperFormInstanceRecord().setBizId("10").setCreateBy("3");
        when(recordRepository.selectByInstanceAndType(5L, "task")).thenReturn(List.of(mine, others));
        stubCount(1L);
        stubRows(List.of());
        // currentUserId() 未登录恒 0，null 分支不可达——锁住不修
        Map<String, Object> result = service.page(5L, "task", 1, 10, null, null, true);
        assertEquals(1L, result.get("total"));
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(anyString(), args.capture());
        assertEquals(9L, args.getValue()[0]);
    }

    @Test
    void onlyMine_过滤后无记录返回空() {
        SuperFormInstanceRecord others = new SuperFormInstanceRecord().setBizId("10").setCreateBy("4");
        when(recordRepository.selectByInstanceAndType(5L, "task")).thenReturn(List.of(others));
        Map<String, Object> result = service.page(5L, "task", 1, 10, null, null, true);
        assertEquals(0L, result.get("total"));
        assertEquals(List.of(), result.get("rows"));
    }

    // ==================== info 类型与行归一化 ====================

    @Test
    void info类型_readFlag绑定当前用户() {
        when(recordRepository.selectByInstanceAndType(5L, "info"))
                .thenReturn(List.of(new SuperFormInstanceRecord().setBizId("9").setCreateBy("3")));
        stubCount(1L);
        stubRows(List.of());
        service.page(5L, "info", 1, 10, null, null);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        // SELECT 段参数排在 WHERE 之前
        assertEquals("3", args.getValue()[0]);
        assertEquals(9L, args.getValue()[1]);
        assertTrue(sql.getValue().contains("AS \"readFlag\""));
        // COUNT 不带 SELECT 段参数
        ArgumentCaptor<Object[]> countArgs = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForObject(anyString(), eq(Long.class), countArgs.capture());
        assertEquals(9L, countArgs.getValue()[0]);
        assertEquals(1, countArgs.getValue().length);
    }

    @Test
    void 行归一化_JSON多值列解析与脏数据按空() {
        stubLinks("9");
        stubCount(1L);
        Map<String, Object> row = new java.util.HashMap<>();
        row.put("id", 9L);
        row.put("participantIds", "[1,2]");
        row.put("tags", "{bad json");
        row.put("ownerId", 3L);
        stubRows(List.of(row));
        doAnswer(inv -> {
            RowCallbackHandler handler = inv.getArgument(1);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getObject("user_id")).thenReturn(3L);
            when(rs.getString("nick_name")).thenReturn("李四");
            handler.processRow(rs);
            return null;
        }).when(jdbcTemplate).query(anyString(), any(RowCallbackHandler.class), any(Object[].class));
        Map<String, Object> result = service.page(5L, "task", 1, 10, null, null);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("rows");
        assertEquals(List.of(1, 2), rows.get(0).get("participantIds"));
        assertEquals(List.of(), rows.get(0).get("tags"));
        assertEquals("李四", rows.get(0).get("ownerName"));
    }

    @Test
    void 行归一化_空页不查用户表() {
        stubLinks("9");
        stubCount(1L);
        stubRows(List.of());
        service.page(5L, "task", 1, 10, null, null);
        verify(jdbcTemplate, never()).query(anyString(), any(RowCallbackHandler.class), any(Object[].class));
    }
}