package org.flowengine.filemanager.web.admin;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AdminFileDeleteController 契约锁定测试（M3 解除后）。
 *
 * <p>数据访问已下沉 FeFileQueryService.findDeletableIdsByHrefs（form 口径），
 * 「路径→文件ID」解析语义（同 href 取首条、按入参顺序、回收站跳过、null 安全）
 * 由 FeFileQueryServiceFileLookupTest 逐字锁定；本类锁住控制器委托参数、
 * 空态判定与全部异常文案（前端可能按文案提示，改字等于改对外表现）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class AdminFileDeleteControllerBehaviorLockTest {

    @Mock
    private FeFileOperationService operationService;
    @Mock
    private FeFileQueryService queryService;

    private AdminFileDeleteController controller() {
        return new AdminFileDeleteController(operationService, queryService);
    }

    private static Map<String, Object> paths(String... paths) {
        Map<String, Object> params = new HashMap<>();
        params.put("path", new ArrayList<>(Arrays.asList(paths)));
        return params;
    }

    @Test
    void 空路径返回请选择要删除的文件() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<?> r = controller().delToRecycle(new HashMap<>());
            assertEquals(500, r.getCode());
            assertEquals("请选择要删除的文件", r.getMsg());
        }
    }

    @Test
    void 路径列表原样透传且解析结果原样委托移动回收站() {
        List<String> paths = List.of("/c.txt", "/a.txt", "/b.txt", "/missing.txt");
        when(queryService.findDeletableIdsByHrefs(paths)).thenReturn(List.of(31L, 11L));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<?> r = controller().delToRecycle(paths("/c.txt", "/a.txt", "/b.txt", "/missing.txt"));
            assertEquals(200, r.getCode());
            assertEquals(Boolean.TRUE, r.getData());
            verify(queryService).findDeletableIdsByHrefs(paths);
            verify(operationService).moveToRecycle(List.of(31L, 11L), "1001");
        }
    }

    @Test
    void 无可删文件返回没有找到可删除的文件() {
        when(queryService.findDeletableIdsByHrefs(List.of("/b.txt"))).thenReturn(List.of());
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<?> r = controller().delToRecycle(paths("/b.txt"));
            assertEquals(500, r.getCode());
            assertEquals("没有找到可删除的文件", r.getMsg());
            verify(operationService, never()).moveToRecycle(anyList(), anyString());
        }
    }

    @Test
    void 移动到回收站异常文案逐字拼接() {
        when(queryService.findDeletableIdsByHrefs(List.of("/a.txt")))
                .thenThrow(new IllegalStateException("db down"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<?> r = controller().delToRecycle(paths("/a.txt"));
            assertEquals(500, r.getCode());
            assertEquals("移动到回收站失败: db down", r.getMsg());
        }
    }

    @Test
    void 还原文件空选择与异常文案逐字() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<?> empty = controller().restoreRecycle(new HashMap<>());
            assertEquals("请选择要还原的文件", empty.getMsg());

            Map<String, Object> params = new HashMap<>();
            params.put("fileId", List.of("7", "8"));
            R<?> ok = controller().restoreRecycle(params);
            assertEquals(200, ok.getCode());
            verify(operationService).restoreFromRecycle(List.of(7L, 8L), "1001");
        }
    }

    @Test
    void 彻底删除空选择与委托参数() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<?> empty = controller().deleteRecycle(new HashMap<>());
            assertEquals("请选择要删除的文件", empty.getMsg());

            Map<String, Object> params = new HashMap<>();
            params.put("fileId", List.of("9"));
            R<?> ok = controller().deleteRecycle(params);
            assertEquals(200, ok.getCode());
            verify(operationService).permanentDelete(List.of(9L), "1001");
        }
    }

    @Test
    void 清空回收站管理员判定按用户ID等于1() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(1L);
            when(operationService.emptyRecycle("1", true)).thenReturn(5);
            R<?> r = controller().emptyRecycle();
            assertEquals(200, r.getCode());
            assertEquals(5, r.getData());
        }
    }
}