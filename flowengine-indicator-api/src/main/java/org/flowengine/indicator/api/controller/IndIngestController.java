package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.api.dto.HomeStatRefreshRequest;
import org.flowengine.indicator.api.dto.RealtimeIngestRequest;
import org.flowengine.indicator.application.service.IndIngestService;
import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 20261115-chenweihua
 * 采集链路写接口（实时接入阶段：实时值批量采集 ＋ 首页统计快照刷新）。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）。
 * 这两个端点供采集链路/集成方推数，非前端演示契约；权限码独立（非 admin 角色需菜单种子授权）。
 */
@Slf4j
@RestController("indicatorIngestController")
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "指标监测-采集接入", description = "实时值采集与首页统计快照刷新（采集链路写入端点）")
public class IndIngestController {

    private final IndIngestService indIngestService;

    /** 批量采集实时值（按 id upsert；SSE/轮询同源反映） */
    @SaCheckPermission("indicator:realtime:ingest")
    @PostMapping("/realtime/ingest")
    @Operation(summary = "批量采集实时值", description = "按 id upsert 实时值；新增须带名称，curve 若提供须 24 点；写后 SSE/轮询同源反映")
    public R<Map<String, Object>> ingestRealtime(@RequestBody RealtimeIngestRequest body) {
        return R.ok(indIngestService.ingestRealtime(body != null ? body.items() : null));
    }

    /** 刷新首页统计快照（企业级口径，非样例表计数） */
    @SaCheckPermission("indicator:home:refresh")
    @PostMapping("/home/stat")
    @Operation(summary = "刷新首页统计快照", description = "企业级口径快照（非样例表计数）；rate 读时现算，写后失效首页缓存")
    public R<IndHomeSummary> refreshHomeStat(@RequestBody HomeStatRefreshRequest body) {
        return R.ok(indIngestService.refreshHomeStat(body != null ? body.stat() : null));
    }
}