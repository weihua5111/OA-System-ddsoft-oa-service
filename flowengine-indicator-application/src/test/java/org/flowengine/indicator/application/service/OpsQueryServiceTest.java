package org.flowengine.indicator.application.service;

import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.flowengine.indicator.domain.model.IndRealtimeItem;
import org.flowengine.indicator.domain.repository.IndOpsRepository;
import org.flowengine.indicator.domain.repository.IndTicketRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261115-chenweihua
 * 运营读服务单测（审计整改 L3：快照行缺失兜底零值，不再 NPE 打成 500）。
 */
@Tag("local")
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@DisplayName("运营读服务（审计整改 L3 零值兜底）")
class OpsQueryServiceTest {

    @Mock
    private IndOpsRepository opsRepository;
    @Mock
    private IndTicketRepository ticketRepository;
    @Mock
    private IndCacheSupport cacheSupport;
    @InjectMocks
    private OpsQueryService service;

    private static IndHomeSummary stat(int total, int ingested) {
        IndHomeSummary s = new IndHomeSummary();
        s.setTotal(total);
        s.setIngested(ingested);
        return s;
    }

    @Test
    @DisplayName("L3：快照行缺失兜底零值汇总，不 NPE，rate=0/demoCount=0")
    void homeSummaryNullRowFallsBackToZero() {
        when(cacheSupport.get(IndCacheSupport.HOME_KEY, IndHomeSummary.class)).thenReturn(null);
        when(opsRepository.findHomeStat()).thenReturn(null);
        IndHomeSummary s = service.homeSummary();
        assertEquals(0, s.getTotal().intValue());
        assertEquals(0, s.getIngested().intValue());
        assertEquals(0, s.getDirect().intValue());
        assertEquals(0, s.getManual().intValue());
        assertEquals(0, s.getMonitored().intValue());
        assertEquals(0.0, s.getRate(), 1e-9);
        assertEquals(0, s.getDemoCount().intValue());
        verify(cacheSupport).put(eq(IndCacheSupport.HOME_KEY), any(IndHomeSummary.class));
    }

    @Test
    @DisplayName("正常行：rate=ingested/total*100（2 位），demoCount 恒 0")
    void homeSummaryComputesRate() {
        when(cacheSupport.get(IndCacheSupport.HOME_KEY, IndHomeSummary.class)).thenReturn(null);
        when(opsRepository.findHomeStat()).thenReturn(stat(1872, 1155));
        IndHomeSummary s = service.homeSummary();
        assertEquals(61.7, s.getRate(), 1e-9);
        assertEquals(0, s.getDemoCount().intValue());
    }

    @Test
    @DisplayName("缓存命中直接返回，不查库")
    void homeSummaryCacheHitSkipsDb() {
        IndHomeSummary cached = stat(1, 1);
        when(cacheSupport.get(IndCacheSupport.HOME_KEY, IndHomeSummary.class)).thenReturn(cached);
        assertSame(cached, service.homeSummary());
        verify(opsRepository, never()).findHomeStat();
    }

    @Test
    @DisplayName("实时值直读库不走缓存（采集后下一轮自然反映新值）")
    void realtimeReadsDbWithoutCache() {
        IndRealtimeItem it = new IndRealtimeItem();
        it.setId("RT01");
        List<IndRealtimeItem> list = List.of(it);
        when(opsRepository.findRealtimeItems()).thenReturn(list);
        assertSame(list, service.realtime());
        verifyNoInteractions(cacheSupport);
    }
}