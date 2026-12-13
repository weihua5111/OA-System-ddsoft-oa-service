package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.GroupQuickAppCommand;
import org.flowengine.application.im.dto.GroupQuickAppDTO;
import org.flowengine.im.domain.model.row.ImGroupQuickApp;
import org.flowengine.im.domain.repository.ImGroupQuickAppRepository;
import org.flowengine.im.domain.repository.ImMultiLevelCachePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ImGroupQuickAppService 行为锁定测试（第二十波 im9 R6-9 端口化前先写先绿）。
 *
 * <p>锁定口径：create 走端口 create() 工厂并全字段赋值（isEnabled int=1、quickAppId 为
 * UUID 字符串、createBy=操作者）；重名抛 IllegalStateException 且不落库；update/delete/
 * toggle 未命中一律抛 IllegalArgumentException("快速应用不存在: " + id)；toggle 经
 * Boolean 重载写 isEnabled；排序批量更新跳过非法 ID、过滤跨群条目、按列表下标覆写
 * displayOrder；查询侧仅保留 enabled 并按 displayOrder 升序；缓存透传口径
 * CACHE_GROUP_INFO="groupInfo"、key="group:"+groupId、TTL=1800s。</p>
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
class ImGroupQuickAppServiceTest {

    /** 行接口测试替身：镜像 ImGroupQuickAppPO 的手写口径（int isEnabled 读、int/Boolean 双写）。 */
    private static final class TestRow implements ImGroupQuickApp {
        private Long id;
        private String groupId, quickAppId, appName, appIcon, appUrl, appType, appConfig, createBy, updateBy;
        private Integer displayOrder;
        private Boolean isEnabled;

        public Long getId() { return id; }
        void setId(Long v) { id = v; }
        public String getGroupId() { return groupId; }
        public void setGroupId(String v) { groupId = v; }
        public String getQuickAppId() { return quickAppId; }
        public void setQuickAppId(String v) { quickAppId = v; }
        public String getAppName() { return appName; }
        public void setAppName(String v) { appName = v; }
        public String getAppIcon() { return appIcon; }
        public void setAppIcon(String v) { appIcon = v; }
        public String getAppUrl() { return appUrl; }
        public void setAppUrl(String v) { appUrl = v; }
        public String getAppType() { return appType; }
        public void setAppType(String v) { appType = v; }
        public String getAppConfig() { return appConfig; }
        public void setAppConfig(String v) { appConfig = v; }
        public Integer getDisplayOrder() { return displayOrder; }
        public void setDisplayOrder(int v) { displayOrder = v; }
        public int getIsEnabled() { return isEnabled != null && isEnabled ? 1 : 0; }
        public void setIsEnabled(int v) { isEnabled = v != 0; }
        public void setIsEnabled(Boolean v) { isEnabled = v; }
        public String getCreateBy() { return createBy; }
        public void setCreateBy(String v) { createBy = v; }
        public String getUpdateBy() { return updateBy; }
        public void setUpdateBy(String v) { updateBy = v; }
    }

    @Mock
    private ImGroupQuickAppRepository quickAppRepository;

    @Mock
    private ImMultiLevelCachePort cacheService;

    /** 同步直跑执行器（Runnable::run）：clearGroupQuickAppCache 的 evict 走 CompletableFuture.runAsync，需内联执行才可 verify。 */
    private ImGroupQuickAppService service;

    @BeforeEach
    void setUp() {
        service = new ImGroupQuickAppService(quickAppRepository, cacheService, Runnable::run);
    }

    private GroupQuickAppCommand command() {
        return new GroupQuickAppCommand("g1", "签到", "icon.png", "https://x", "link", "{}", 3);
    }

    private ImGroupQuickApp row(String groupId, String name, int order, int enabled) {
        TestRow app = new TestRow();
        app.setGroupId(groupId);
        app.setAppName(name);
        app.setDisplayOrder(order);
        app.setIsEnabled(enabled);
        return app;
    }

    /** 缓存直通：把 loader 结果原样回传，等价于多级缓存未命中回填路径。 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void passthroughCache() {
        when(cacheService.get(anyString(), anyString(), any(Class.class), any(Callable.class), anyLong()))
                .thenAnswer(inv -> ((Callable) inv.getArgument(3)).call());
    }

    @Test
    void 创建走端口工厂并逐字段落值() {
        ImGroupQuickApp created = new TestRow();
        when(quickAppRepository.create()).thenReturn(created);
        when(quickAppRepository.checkAppExists("g1", "签到")).thenReturn(0);

        GroupQuickAppDTO dto = service.createQuickApp(command(), "u9");

        ArgumentCaptor<ImGroupQuickApp> captor = ArgumentCaptor.forClass(ImGroupQuickApp.class);
        verify(quickAppRepository).insert(captor.capture());
        assertSame(created, captor.getValue());
        assertEquals("g1", created.getGroupId());
        assertEquals("签到", created.getAppName());
        assertEquals("icon.png", created.getAppIcon());
        assertEquals("https://x", created.getAppUrl());
        assertEquals("link", created.getAppType());
        assertEquals("{}", created.getAppConfig());
        assertEquals(3, created.getDisplayOrder());
        assertEquals(1, created.getIsEnabled());
        assertEquals("u9", created.getCreateBy());
        assertNotNull(created.getQuickAppId());
        assertTrue(created.getQuickAppId().contains("-"), "quickAppId 应为 UUID 字符串口径");
        assertEquals(created.getQuickAppId(), dto.quickAppId());
        assertEquals(Boolean.TRUE, dto.isEnabled());
    }

    @Test
    void 重名创建抛错且不落库不清缓存() {
        when(quickAppRepository.checkAppExists("g1", "签到")).thenReturn(1);

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.createQuickApp(command(), "u9"));

        assertEquals("该应用已存在: 签到", e.getMessage());
        verify(quickAppRepository, never()).insert(any());
        verify(cacheService, never()).evict(anyString(), anyString());
    }

    @Test
    void 更新未命中抛参数异常命中则覆写字段并清缓存() {
        when(quickAppRepository.selectById("missing")).thenReturn(null);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.updateQuickApp("missing", command(), "u9"));
        assertEquals("快速应用不存在: missing", e.getMessage());

        TestRow app = new TestRow();
        app.setGroupId("g1");
        app.setQuickAppId("q1");
        app.setAppName("旧名");
        app.setDisplayOrder(9);
        app.setIsEnabled(1);
        when(quickAppRepository.selectById("q1")).thenReturn(app);

        GroupQuickAppDTO dto = service.updateQuickApp("q1", command(), "u9");

        verify(quickAppRepository).updateById(app);
        assertEquals("签到", app.getAppName());
        assertEquals("u9", app.getUpdateBy());
        assertEquals("q1", dto.quickAppId());
        assertEquals("签到", dto.appName());
        assertEquals(Boolean.TRUE, dto.isEnabled());
    }

    @Test
    void 删除未命中抛错命中则按ID删除并清所属群缓存() {
        when(quickAppRepository.selectById("missing")).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> service.deleteQuickApp("missing", "u9"));

        ImGroupQuickApp app = row("g7", "名", 0, 1);
        when(quickAppRepository.selectById("q1")).thenReturn(app);

        service.deleteQuickApp("q1", "u9");

        verify(quickAppRepository).deleteById("q1");
        verify(cacheService).evict(eq("groupInfo"), eq("group:g7"));
    }

    @Test
    void 启停用Boolean重载写isEnabled并回显DTO() {
        TestRow app = (TestRow) row("g1", "名", 0, 1);
        app.setQuickAppId("q1");
        when(quickAppRepository.selectById("q1")).thenReturn(app);

        GroupQuickAppDTO on = service.toggleQuickApp("q1", true, "u9");
        assertEquals(1, app.getIsEnabled());
        assertTrue(on.isEnabled());

        GroupQuickAppDTO off = service.toggleQuickApp("q1", false, "u9");
        assertEquals(0, app.getIsEnabled());
        assertEquals(Boolean.FALSE, off.isEnabled());
        verify(quickAppRepository, times(2)).updateById(app);
    }

    @Test
    void 排序更新跳过非法ID过滤跨群按下标覆写() {
        TestRow inGroup = (TestRow) row("g1", "a", 5, 1);
        TestRow foreign = (TestRow) row("g2", "b", 6, 1);
        inGroup.setId(1L);
        foreign.setId(2L);
        // 服务把 "1"/"2" 都解析进批量 ID 列表（"abc"/"" 被 parseQuickAppId 跳过）
        when(quickAppRepository.selectBatchIds(List.of(1L, 2L))).thenReturn(List.of(inGroup, foreign));

        service.updateDisplayOrder("g1", List.of("1", "abc", "", "2"), "u9");

        // "abc"/"" 非法被跳过；id=2 属 g2 被过滤；g1 条目按列表下标(0)覆写
        assertEquals(0, inGroup.getDisplayOrder().intValue());
        assertEquals("u9", inGroup.getUpdateBy());
        assertEquals(6, foreign.getDisplayOrder().intValue());
        verify(quickAppRepository).updateById(inGroup);
        verify(quickAppRepository, never()).updateById(foreign);
        verify(quickAppRepository, never()).selectById(anyString());
    }

    @Test
    void 列表查询过滤启用并按displayOrder升序() {
        passthroughCache();
        when(quickAppRepository.selectEnabledByGroupId("g1")).thenReturn(List.of(
                row("g1", "后", 2, 1), row("g1", "前", 1, 1), row("g1", "禁用", 0, 0)));

        List<GroupQuickAppDTO> result = service.getGroupQuickApps("g1");

        assertEquals(List.of("前", "后"), result.stream().map(GroupQuickAppDTO::appName).toList());
        verify(cacheService).get(eq("groupInfo"), eq("group:g1"), eq(List.class), any(Callable.class), eq(1800L));
    }

    @Test
    void 缓存返回null时列表接口返回空表() {
        when(cacheService.get(anyString(), anyString(), any(Class.class), any(Callable.class), anyLong()))
                .thenReturn(null);

        List<GroupQuickAppDTO> result = service.getGroupQuickApps("g1");

        assertEquals(List.of(), result);
        verify(quickAppRepository, never()).selectEnabledByGroupId(anyString());
    }

}
