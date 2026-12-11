package org.flowengine.home.application.home.service;

import org.flowengine.home.domain.model.home.aggregate.HomePanel;
import org.flowengine.home.domain.repository.HomePanelRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 首页面板服务行为锁定测试（重构前先写先绿，home 域首批测试）。
 *
 * <p>锁定公共入口的<b>当前</b>行为：缓存键格式与 30 分钟 TTL、Redis 故障降级取向、
 * 用户级缺失回退全局默认、新建缺省值（delFlag/tenantCode/双时间同值）、
 * 更新时 null 覆盖名称配置、默认标记只升不降的存量口径、setDefault 联动时机。
 * 规则搬进聚合根后本文件一行不改，仍须全绿。
 */
// 生产代码刻意沿用 deprecated 的 set(K,V,long,TimeUnit) 重载，测试锁定同一调用形态
@SuppressWarnings("deprecation")
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class HomePanelServiceBehaviorLockTest {

    private static final String UID = "u1";
    private static final String CODE = "p1";
    private static final String CACHE_KEY = "fe:panel:p1:u1";

    @Mock
    private HomePanelRepository panelRepository;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private ValueOperations<String, Object> valueOperations;

    private HomePanelService service() {
        return new HomePanelService(panelRepository, redisTemplate);
    }

    private HomePanel panel(Long id, String isDefault) {
        return HomePanel.builder().id(id).panelCode(CODE).panelName("旧名")
                .panelConfig("{}").isDefault(isDefault).userId(UID)
                .createBy("creator").createTime(LocalDateTime.of(2026, 1, 1, 0, 0))
                .delFlag("0").tenantCode("").build();
    }

    // ==================== 查询 ====================

    @Test
    void 取全部面板_透传仓储() {
        List<HomePanel> panels = List.of(panel(1L, "0"));
        when(panelRepository.findByUserId(UID)).thenReturn(panels);
        assertSame(panels, service().getPanels(UID));
    }

    @Test
    void 取默认面板_透传仓储() {
        HomePanel p = panel(1L, "1");
        when(panelRepository.findDefaultPanel()).thenReturn(p);
        assertSame(p, service().getDefaultPanel());
    }

    @Test
    void 按编码取面板_缓存命中直返不查库() {
        HomePanel cached = panel(1L, "0");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CACHE_KEY)).thenReturn(cached);
        assertSame(cached, service().getPanelByCode(CODE, UID));
        verifyNoInteractions(panelRepository);
    }

    @Test
    void 按编码取面板_缓存类型不符视为未命中() {
        HomePanel fromDb = panel(2L, "0");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CACHE_KEY)).thenReturn("not a panel");
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(fromDb);
        assertSame(fromDb, service().getPanelByCode(CODE, UID));
    }

    @Test
    void 按编码取面板_缓存读取异常降级查库() {
        HomePanel fromDb = panel(2L, "0");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CACHE_KEY)).thenThrow(new RuntimeException("redis down"));
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(fromDb);
        assertSame(fromDb, service().getPanelByCode(CODE, UID));
    }

    @Test
    void 按编码取面板_用户级缺失回退全局默认() {
        HomePanel global = panel(3L, "1");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CACHE_KEY)).thenReturn(null);
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(null);
        when(panelRepository.findDefaultPanel()).thenReturn(global);
        assertSame(global, service().getPanelByCode(CODE, UID));
        verify(valueOperations).set(CACHE_KEY, global, 30, TimeUnit.MINUTES);
    }

    @Test
    void 按编码取面板_查得面板回填缓存30分钟() {
        HomePanel fromDb = panel(2L, "0");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CACHE_KEY)).thenReturn(null);
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(fromDb);
        assertSame(fromDb, service().getPanelByCode(CODE, UID));
        verify(valueOperations).set(CACHE_KEY, fromDb, 30, TimeUnit.MINUTES);
        verify(panelRepository, never()).findDefaultPanel();
    }

    @Test
    void 按编码取面板_缓存回写异常仍返回面板() {
        HomePanel fromDb = panel(2L, "0");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CACHE_KEY)).thenReturn(null);
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(fromDb);
        doThrow(new RuntimeException("redis down")).when(valueOperations)
                .set(eq(CACHE_KEY), any(), anyLong(), any(TimeUnit.class));
        assertSame(fromDb, service().getPanelByCode(CODE, UID));
    }

    @Test
    void 按编码取面板_两级皆空返回null且不写缓存() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CACHE_KEY)).thenReturn(null);
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(null);
        when(panelRepository.findDefaultPanel()).thenReturn(null);
        assertNull(service().getPanelByCode(CODE, UID));
        verify(valueOperations, never()).set(eq(CACHE_KEY), any(), anyLong(), any(TimeUnit.class));
    }

    // ==================== 保存 ====================

    @Test
    void 保存_新建缺省值全量锁定() {
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(null);
        when(panelRepository.save(any(HomePanel.class))).thenAnswer(inv -> inv.getArgument(0));

        assertTrue(service().savePanel(UID, CODE, "名称", "{\"a\":1}", false));
        ArgumentCaptor<HomePanel> captor = ArgumentCaptor.forClass(HomePanel.class);
        verify(panelRepository).save(captor.capture());
        HomePanel saved = captor.getValue();
        assertEquals(CODE, saved.getPanelCode());
        assertEquals("名称", saved.getPanelName());
        assertEquals("{\"a\":1}", saved.getPanelConfig());
        assertEquals("0", saved.getIsDefault());
        assertEquals(UID, saved.getUserId());
        assertEquals("0", saved.getDelFlag());
        assertEquals(UID, saved.getCreateBy());
        assertEquals(UID, saved.getUpdateBy());
        assertNotNull(saved.getCreateTime());
        assertSame(saved.getCreateTime(), saved.getUpdateTime());
        assertEquals("", saved.getTenantCode());
        verify(panelRepository, never()).setDefault(any(), any());
        verify(redisTemplate).delete(CACHE_KEY);
    }

    @Test
    void 保存_新建默认面板置1并联动setDefault() {
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(null);
        HomePanel persisted = panel(9L, "1");
        when(panelRepository.save(any(HomePanel.class))).thenReturn(persisted);

        assertTrue(service().savePanel(UID, CODE, "名称", "{}", true));
        ArgumentCaptor<HomePanel> captor = ArgumentCaptor.forClass(HomePanel.class);
        verify(panelRepository).save(captor.capture());
        assertEquals("1", captor.getValue().getIsDefault());
        verify(panelRepository).setDefault(9L, UID);
    }

    @Test
    void 保存_更新覆盖名称配置且null同样覆盖() {
        HomePanel existing = panel(9L, "0");
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(existing);
        when(panelRepository.save(existing)).thenReturn(existing);

        assertTrue(service().savePanel(UID, CODE, null, null, false));
        assertNull(existing.getPanelName());
        assertNull(existing.getPanelConfig());
        assertEquals(UID, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertEquals("creator", existing.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), existing.getCreateTime());
        verify(panelRepository, never()).setDefault(any(), any());
    }

    @Test
    void 保存_更新不降级默认标记存量口径() {
        HomePanel existing = panel(9L, "1");
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(existing);
        when(panelRepository.save(existing)).thenReturn(existing);

        assertTrue(service().savePanel(UID, CODE, "新名", "{}", false));
        assertEquals("1", existing.getIsDefault());
        verify(panelRepository, never()).setDefault(any(), any());
    }

    @Test
    void 保存_更新置默认联动setDefault() {
        HomePanel existing = panel(9L, "0");
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(existing);
        when(panelRepository.save(existing)).thenReturn(existing);

        assertTrue(service().savePanel(UID, CODE, "新名", "{}", true));
        assertEquals("1", existing.getIsDefault());
        verify(panelRepository).setDefault(9L, UID);
        verify(redisTemplate).delete(CACHE_KEY);
    }

    @Test
    void 保存_缓存删除异常仍返回true() {
        HomePanel existing = panel(9L, "0");
        when(panelRepository.findByPanelCode(CODE, UID)).thenReturn(existing);
        when(panelRepository.save(existing)).thenReturn(existing);
        when(redisTemplate.delete(CACHE_KEY)).thenThrow(new RuntimeException("redis down"));

        assertTrue(service().savePanel(UID, CODE, "新名", "{}", false));
    }

    // ==================== 删除与统计 ====================

    @Test
    void 删除_按影响行数判定() {
        when(panelRepository.delete(9L, UID)).thenReturn(1);
        assertTrue(service().deletePanel(9L, UID));
        when(panelRepository.delete(8L, UID)).thenReturn(0);
        assertFalse(service().deletePanel(8L, UID));
    }

    @Test
    void 统计_总数与首个默认面板() {
        HomePanel normal = panel(1L, "0");
        HomePanel def1 = panel(2L, "1");
        HomePanel def2 = panel(3L, "1");
        when(panelRepository.findByUserId(UID)).thenReturn(List.of(normal, def1, def2));
        Map<String, Object> stats = service().getPanelStats(UID);
        assertEquals(3, stats.get("totalPanels"));
        assertSame(def1, stats.get("defaultPanel"));
    }

    @Test
    void 统计_无面板时总数0默认null() {
        when(panelRepository.findByUserId(UID)).thenReturn(List.of());
        Map<String, Object> stats = service().getPanelStats(UID);
        assertEquals(0, stats.get("totalPanels"));
        assertNull(stats.get("defaultPanel"));
    }
}