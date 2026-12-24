package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import java.util.Map;
import org.flowengine.common.core.domain.R;
import org.flowengine.web.service.AiOutboxTraceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 协作任务 Outbox 事件追踪与重放（E-TRACE）。 */
@RestController
@RequestMapping("/oa/task/trace")
public class OaTaskTraceController {

    private final AiOutboxTraceService traceService;

    public OaTaskTraceController(AiOutboxTraceService traceService) {
        this.traceService = traceService;
    }

    @GetMapping("/events")
    @SaCheckPermission("task:task:edit")
    public R<?> events(@RequestParam(required = false) String aggregateType,
                       @RequestParam(required = false) String aggregateId,
                       @RequestParam(defaultValue = "50") int limit) {
        return R.ok(traceService.listEvents(null, aggregateType, aggregateId, limit));
    }

    @PostMapping("/replay/{eventId}")
    @SaCheckPermission("task:task:edit")
    public R<?> replay(@PathVariable String eventId) {
        boolean ok = traceService.replay(null, eventId);
        return R.ok(Map.of("success", ok, "eventId", eventId));
    }
}