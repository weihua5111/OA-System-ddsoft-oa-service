package org.flowengine.infrastructure.persistence.outbox;

import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.flowengine.system.service.impl.FaultInjectionService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** GS-02 WP-6：生产活跃的 AI Outbox 中继（AiOutboxRelay）queue 注入挂载点与真实积压观测。 */
@Tag("local")
class AiOutboxRelayFaultInjectionTest {

    @Test
    void queueFaultShouldPauseRelayAndReportRealBacklogObservation() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(Long.class))).thenReturn(7L);
        FaultInjectionService fi = new FaultInjectionService((SysOpsActionEventMapper) null, true);
        AiOutboxRelay relay = new AiOutboxRelay(jdbc, publisher);
        relay.setFaultInjection(fi);

        fi.activate(FaultInjectionService.TYPE_QUEUE, Map.of("backpressureThreshold", 1000), 60);
        relay.relay();

        // 注入期间不领取批次、不标记 PUBLISHED：事件保持 PENDING，不丢不重
        verify(jdbc, never()).query(anyString(), any(SqlParameterSource.class), any(RowMapper.class));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
        Map<?, ?> view = (Map<?, ?>) ((Map<?, ?>) fi.status().get("faults")).get("queue");
        assertEquals(Boolean.TRUE, view.get("degradeActivated"));
        assertEquals("outbox-paused", view.get("degradePath"));
        assertEquals(7L, ((Number) view.get("peakBacklogDuringFault")).longValue());
        assertEquals("ai_outbox_event:PENDING", view.get("backlogSource"));
        // 未测到的字段不臆造：恢复后是否零丢失/零重复需真实消费链路验证，不在此上报 replayable/lostMessages/duplicateConsumes
        org.junit.jupiter.api.Assertions.assertNull(view.get("replayable"));

        // 恢复后继续消费（空批次不触发更新）
        fi.deactivate(FaultInjectionService.TYPE_QUEUE);
        when(jdbc.query(anyString(), any(SqlParameterSource.class), any(RowMapper.class))).thenReturn(List.of());
        relay.relay();
        verify(jdbc, times(1)).query(anyString(), any(SqlParameterSource.class), any(RowMapper.class));
    }

    @Test
    void relayShouldConsumeNormallyWhenFaultInjectionAbsentOrDisabled() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        when(jdbc.query(anyString(), any(SqlParameterSource.class), any(RowMapper.class))).thenReturn(List.of());
        AiOutboxRelay relay = new AiOutboxRelay(jdbc, publisher);
        relay.relay();
        relay.setFaultInjection(new FaultInjectionService((SysOpsActionEventMapper) null, false));
        relay.relay();
        verify(jdbc, times(2)).query(anyString(), any(SqlParameterSource.class), any(RowMapper.class));
        verify(jdbc, never()).queryForObject(anyString(), any(SqlParameterSource.class), eq(Long.class));
    }
}
