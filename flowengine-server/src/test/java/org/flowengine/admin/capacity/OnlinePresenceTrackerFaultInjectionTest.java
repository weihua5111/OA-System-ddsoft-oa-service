package org.flowengine.admin.capacity;

import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.flowengine.system.service.impl.FaultInjectionService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** GS-02 WP-6：OnlinePresenceTracker redis 注入挂载点——激活时进入本地回退并上报真实降级观测，未激活/关闭时 no-op。 */
@Tag("local")
class OnlinePresenceTrackerFaultInjectionTest {

    private static boolean redisFaultActive(OnlinePresenceTracker tracker) throws Exception {
        Method m = OnlinePresenceTracker.class.getDeclaredMethod("redisFaultActive");
        m.setAccessible(true);
        return (Boolean) m.invoke(tracker);
    }

    @Test
    void redisInjectionShouldReportLocalFallbackAndBeNoOpWhenInactive() throws Exception {
        OnlinePresenceTracker tracker = new OnlinePresenceTracker(new CapacityProperties());
        // 未装配/未激活：不进入降级
        assertFalse(redisFaultActive(tracker));

        FaultInjectionService fi = new FaultInjectionService((SysOpsActionEventMapper) null, true);
        tracker.setFaultInjection(fi);
        assertFalse(redisFaultActive(tracker));

        fi.activate(FaultInjectionService.TYPE_REDIS, Map.of(), 60);
        assertTrue(redisFaultActive(tracker));
        Map<?, ?> view = (Map<?, ?>) ((Map<?, ?>) fi.status().get("faults")).get("redis");
        assertEquals(Boolean.TRUE, view.get("degradeActivated"));
        assertEquals("presence-local-fallback", view.get("degradePath"));

        // 恢复后不再进入降级，观测随状态清理
        fi.deactivate(FaultInjectionService.TYPE_REDIS);
        assertFalse(redisFaultActive(tracker));
        assertNull(((Map<?, ?>) ((Map<?, ?>) fi.status().get("faults")).get("redis")).get("degradePath"));

        // 总开关关闭：挂载点 no-op
        FaultInjectionService disabled = new FaultInjectionService((SysOpsActionEventMapper) null, false);
        OnlinePresenceTracker tracker2 = new OnlinePresenceTracker(new CapacityProperties());
        tracker2.setFaultInjection(disabled);
        assertFalse(redisFaultActive(tracker2));
    }
}
