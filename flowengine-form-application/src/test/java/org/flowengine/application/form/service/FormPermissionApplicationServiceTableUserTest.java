package org.flowengine.application.form.service;

import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.domain.model.form.repository.FormTablePermissionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 表格使用权限下沉行为锁定测试。
 *
 * <p>2026-12-12 M3 存量债务解除：FormTablePermissionController 原直连
 * FormTablePermissionMapper，6 个数据访问方法下沉到本服务。下沉前先锁住
 * 原 Controller 的行为口径：参数原样透传、列表顺序不改、空名单不拦截、
 * 权限判定 count != null && count > 0、异常原样上抛（Controller 的
 * 「获取失败: / 保存失败: / 删除失败: / 检查失败: 」文案依赖异常消息逐字拼接，
 * 服务层吞异常或改消息都会改变对外表现）。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
class FormPermissionApplicationServiceTableUserTest {

    @Mock
    private FormDesignRepository repository;

    @Mock
    private FormTablePermissionRepository tablePermissionRepository;

    @InjectMocks
    private FormPermissionApplicationService service;

    // ==================== 获取人员列表 ====================

    @Test
    void 人员列表原样透传且保持顺序() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(row("userId", "3"));
        rows.add(row("userId", "1"));
        rows.add(row("userId", "2"));
        when(tablePermissionRepository.getTableUserList(7)).thenReturn(rows);

        List<Map<String, Object>> actual = service.getTableUserList(7);

        assertSame(rows, actual, "列表必须原样透传，排序由 SQL 侧 user_name ASC 保证，服务层不得重排");
        assertEquals(List.of("3", "1", "2"),
                actual.stream().map(r -> r.get("userId")).toList());
        verify(tablePermissionRepository).getTableUserList(7);
        verifyNoInteractions(repository);
    }

    @Test
    void 人员列表空结果原样返回() {
        List<Map<String, Object>> empty = List.of();
        when(tablePermissionRepository.getTableUserList(9)).thenReturn(empty);

        assertSame(empty, service.getTableUserList(9));
    }

    // ==================== 保存 / 批量保存 ====================

    @Test
    void 保存单个用户参数原样透传() {
        service.saveTableUser(7, "1001");

        verify(tablePermissionRepository).saveTableUser(7, "1001");
        verifyNoInteractions(repository);
    }

    @Test
    void 批量保存名单顺序与内容原样透传() {
        List<String> userIds = List.of("3", "1", "2", "1");
        service.batchSaveTableUser(7, userIds);

        // 不去重、不重排、不补默认值：与原 Controller 直连 Mapper 的口径逐字一致
        verify(tablePermissionRepository).batchSaveTableUser(7, userIds);
    }

    @Test
    void 批量保存空名单也照常下发不擅自拦截() {
        List<String> empty = List.of();
        service.batchSaveTableUser(7, empty);

        // 原实现空名单直接进 SQL（VALUES 为空会抛 SQL 异常 → Controller 文案「保存失败: ...」），
        // 服务层加空名单守卫会改变失败取向，这里锁住「不拦截」
        verify(tablePermissionRepository).batchSaveTableUser(7, empty);
    }

    // ==================== 删除 ====================

    @Test
    void 删除单个用户参数原样透传() {
        service.deleteTableUser(7, "1001");

        verify(tablePermissionRepository).deleteTableUser(7, "1001");
        verifyNoInteractions(repository);
    }

    @Test
    void 删除全部用户仅按formId下发() {
        service.deleteAllTableUser(7);

        verify(tablePermissionRepository).deleteAllTableUser(7);
        verifyNoInteractions(repository);
    }

    // ==================== 权限判定边界 ====================

    @Test
    void 计数大于零判有权限() {
        when(tablePermissionRepository.existsTableUser(7, "1001")).thenReturn(1);
        assertTrue(service.hasTablePermission(7, "1001"));

        when(tablePermissionRepository.existsTableUser(7, "1001")).thenReturn(5);
        assertTrue(service.hasTablePermission(7, "1001"));
    }

    @Test
    void 计数为零或null或负数判无权限() {
        // 原 Controller 口径：count != null && count > 0，三种边界逐一锁住
        when(tablePermissionRepository.existsTableUser(7, "1001")).thenReturn(0);
        assertFalse(service.hasTablePermission(7, "1001"));

        when(tablePermissionRepository.existsTableUser(7, "1001")).thenReturn(null);
        assertFalse(service.hasTablePermission(7, "1001"));

        when(tablePermissionRepository.existsTableUser(7, "1001")).thenReturn(-1);
        assertFalse(service.hasTablePermission(7, "1001"));
    }

    // ==================== 失败取向：异常原样上抛 ====================

    @Test
    void 六个入口的仓储异常都原样上抛不吞不改消息() {
        RuntimeException boom = new RuntimeException("数据库超时");
        when(tablePermissionRepository.getTableUserList(anyInt())).thenThrow(boom);
        when(tablePermissionRepository.existsTableUser(anyInt(), anyString())).thenThrow(boom);
        when(tablePermissionRepository.saveTableUser(anyInt(), anyString())).thenThrow(boom);
        when(tablePermissionRepository.batchSaveTableUser(anyInt(), any())).thenThrow(boom);
        when(tablePermissionRepository.deleteTableUser(anyInt(), anyString())).thenThrow(boom);
        when(tablePermissionRepository.deleteAllTableUser(anyInt())).thenThrow(boom);

        // Controller 的 catch 按「前缀 + e.getMessage()」拼文案，异常实例与消息必须原样到达
        assertSame(boom, assertThrows(RuntimeException.class, () -> service.getTableUserList(7)));
        assertSame(boom, assertThrows(RuntimeException.class, () -> service.saveTableUser(7, "1001")));
        assertSame(boom, assertThrows(RuntimeException.class, () -> service.batchSaveTableUser(7, List.of("1001"))));
        assertSame(boom, assertThrows(RuntimeException.class, () -> service.deleteTableUser(7, "1001")));
        assertSame(boom, assertThrows(RuntimeException.class, () -> service.deleteAllTableUser(7)));
        assertSame(boom, assertThrows(RuntimeException.class, () -> service.hasTablePermission(7, "1001")));
    }

    private static Map<String, Object> row(String key, Object value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(key, value);
        return map;
    }
}