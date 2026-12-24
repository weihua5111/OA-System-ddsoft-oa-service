package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.EventBackboneActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 事件骨干治理 API。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/events/backbone")
public class EventBackboneController {

    private final EventBackboneActionPort port;

    @SaCheckPermission("system:config:edit")
    @PostMapping("/publish")
    public R<Map<String, Object>> publish(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = (Map<String, Object>) body.get("payload");
        return R.ok(port.publish(str(body.get("eventType")), str(body.get("version")),
            str(body.get("aggregateType")), str(body.get("aggregateId")), payload, str(body.get("correlationId"))));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/schemas/{eventType}/{version}")
    public R<Map<String, Object>> registerSchema(@PathVariable String eventType, @PathVariable String version,
                                                 @RequestBody Map<String, Object> schema) {
        return R.ok(port.registerSchema(eventType, version, schema));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/schemas/{eventType}/compat")
    public R<Map<String, Object>> compat(@PathVariable String eventType,
                                         @RequestParam String from, @RequestParam String to) {
        return R.ok(port.checkCompatibility(eventType, from, to));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/dispatch")
    public R<Map<String, Object>> dispatch(@RequestParam(defaultValue = "100") int limit) {
        return R.ok(port.dispatchPending(limit));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/trace/{correlationId}")
    public R<List<Map<String, Object>>> trace(@PathVariable String correlationId) {
        return R.ok(port.listByCorrelation(correlationId));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/dead-letters")
    public R<List<Map<String, Object>>> deadLetters() {
        return R.ok(port.deadLetters());
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/{eventId}/replay")
    public R<Map<String, Object>> replay(@PathVariable String eventId) {
        return R.ok(port.replay(eventId));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/consume")
    public R<Map<String, Object>> consume(@RequestBody Map<String, Object> body) {
        return R.ok(port.consumeOnce(str(body.get("consumer")), str(body.get("eventId"))));
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}