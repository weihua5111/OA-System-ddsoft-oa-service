package org.flowengine.indicator.application.service;

import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndHealth;
import org.flowengine.indicator.domain.model.IndUnitConversion;
import org.flowengine.indicator.domain.repository.IndOrgRepository;
import org.flowengine.indicator.domain.repository.IndRealtimeChannelHealth;
import org.flowengine.indicator.domain.repository.IndUnitConversionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261115-chenweihua
 * 健康检查单测（任务书 §7.5 三依赖探活；审计整改：ok=false 不得 200，须抛 503 由 advice 映真实 5xx）。
 *
 * <p>TenantHelper.dynamic 依赖 SpringUtils/SaToken 上下文，纯单测里 mockStatic 隔离：
 * 直接执行 supplier，只验证服务的探针编排与 503 语义，不验证租户框架本身。</p>
 */
@Tag("local")
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@DisplayName("健康检查（任务书 §7.5 三依赖探活）")
class MetaQueryServiceTest {

    @Mock
    private IndOrgRepository orgRepository;
    @Mock
    private IndUnitConversionRepository unitConversionRepository;
    @Mock
    private IndCacheSupport cacheSupport;
    @Mock
    private IndRealtimeChannelHealth realtimeChannel;
    @InjectMocks
    private MetaQueryService service;

    private MockedStatic<TenantHelper> tenantMock;

    @BeforeEach
    void setUp() {
        tenantMock = mockStatic(TenantHelper.class);
        tenantMock.when(() -> TenantHelper.dynamic(anyString(), any(Supplier.class)))
            .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
    }

    @AfterEach
    void tearDown() {
        tenantMock.close();
    }

    @Test
    @DisplayName("数据库不可达：抛 503，不再探缓存/通道")
    void dbUnreachable503() {
        when(unitConversionRepository.findAll()).thenThrow(new RuntimeException("connection refused"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.health());
        assertEquals(503, ex.getCode().intValue());
        assertTrue(ex.getMessage().contains("数据库"));
        verify(cacheSupport, never()).probe();
    }

    @Test
    @DisplayName("缓存不可达：抛 503")
    void cacheUnreachable503() {
        when(unitConversionRepository.findAll()).thenReturn(List.of());
        when(cacheSupport.probe()).thenReturn(false);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.health());
        assertEquals(503, ex.getCode().intValue());
        assertTrue(ex.getMessage().contains("缓存"));
    }

    @Test
    @DisplayName("实时通道停机：抛 503")
    void channelDown503() {
        when(unitConversionRepository.findAll()).thenReturn(List.of());
        when(cacheSupport.probe()).thenReturn(true);
        when(realtimeChannel.isHealthy()).thenReturn(false);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.health());
        assertEquals(503, ex.getCode().intValue());
        assertTrue(ex.getMessage().contains("实时通道"));
    }

    @Test
    @DisplayName("三依赖健康：ok=true 并附 db/cache/realtimeConnections")
    void allHealthy() {
        when(unitConversionRepository.findAll()).thenReturn(List.<IndUnitConversion>of());
        when(cacheSupport.probe()).thenReturn(true);
        when(realtimeChannel.isHealthy()).thenReturn(true);
        when(realtimeChannel.activeConnections()).thenReturn(3);
        IndHealth h = service.health();
        assertTrue(h.isOk());
        assertEquals("indicator-monitor", h.getService());
        assertNotNull(h.getTime());
        assertEquals("ok", h.getDb());
        assertEquals("ok", h.getCache());
        assertEquals(3, h.getRealtimeConnections().intValue());
    }

    @Test
    @DisplayName("0 连接不是故障：通道存活即 ok（连接数仅观测）")
    void zeroConnectionsStillHealthy() {
        when(unitConversionRepository.findAll()).thenReturn(List.<IndUnitConversion>of());
        when(cacheSupport.probe()).thenReturn(true);
        when(realtimeChannel.isHealthy()).thenReturn(true);
        when(realtimeChannel.activeConnections()).thenReturn(0);
        IndHealth h = service.health();
        assertTrue(h.isOk());
        assertEquals(0, h.getRealtimeConnections().intValue());
    }
}