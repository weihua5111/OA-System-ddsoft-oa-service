package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.indicator.application.service.GovernanceQueryService;
import org.flowengine.indicator.application.service.IndicatorQueryService;
import org.flowengine.indicator.application.service.OpsQueryService;
import org.flowengine.indicator.domain.model.IndAlertMeta;
import org.flowengine.indicator.domain.model.IndAssessRow;
import org.flowengine.indicator.domain.model.IndBenchmarkRow;
import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.flowengine.indicator.domain.model.IndMetaLog;
import org.flowengine.indicator.domain.model.IndMetaUser;
import org.flowengine.indicator.domain.model.IndNoticeItem;
import org.flowengine.indicator.domain.model.IndNotifyChannel;
import org.flowengine.indicator.domain.model.IndOpsIngestRow;
import org.flowengine.indicator.domain.model.IndOpsTraceRow;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndRealtimeItem;
import org.flowengine.indicator.domain.model.IndScene;
import org.flowengine.indicator.domain.model.IndSubscription;
import org.flowengine.indicator.domain.model.IndSupervision;
import org.flowengine.indicator.domain.model.IndTargetRow;
import org.flowengine.indicator.domain.model.IndTicket;
import org.flowengine.indicator.domain.model.IndTodoItem;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 20261115-chenweihua
 * 运营台账读接口（B3）：工单/督办/考核/对标/场景/实时/采集/溯源/责任人/日志/公告/待办/首页/订阅/渠道。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）。
 */
@Slf4j
@RestController("indicatorOpsController")
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "指标监测-运营台账读", description = "运营台账只读查询：工单、督办、考核、对标、场景、实时值、采集溯源、日志、首页汇总、订阅等")
public class OpsController {

    private final OpsQueryService opsQueryService;
    private final IndicatorQueryService indicatorQueryService;
    private final GovernanceQueryService governanceQueryService;

    /** 工单列表（分页，不传 page/pageSize 返回全量） */
    @SaCheckPermission("indicator:ticket:list")
    @GetMapping("/tickets")
    @Operation(summary = "工单列表（分页，缺省返回全量）")
    public R<IndPage<IndTicket>> tickets(IndQuery query) {
        return R.ok(opsQueryService.tickets(query));
    }

    /** 督办任务 */
    @SaCheckPermission("indicator:supervision:list")
    @GetMapping("/supervision/tasks")
    @Operation(summary = "督办任务列表")
    public R<IndPage<IndSupervision>> supervision() {
        return R.ok(opsQueryService.supervisions());
    }

    /** 考核评分（total/rank 读时现算） */
    @SaCheckPermission("indicator:assess:list")
    @GetMapping("/assess/scores")
    @Operation(summary = "考核评分（total/rank 读时现算）")
    public R<List<IndAssessRow>> assessScores() {
        return R.ok(opsQueryService.assessScores());
    }

    /** 对标数据 */
    @SaCheckPermission("indicator:assess:list")
    @GetMapping("/assess/benchmark")
    @Operation(summary = "对标数据")
    public R<List<IndBenchmarkRow>> benchmark() {
        return R.ok(indicatorQueryService.benchmark());
    }

    /** 监测场景（followed 按当前用户判定） */
    @SaCheckPermission("indicator:scene:list")
    @GetMapping("/scenes")
    @Operation(summary = "监测场景（followed 按当前用户判定）")
    public R<List<IndScene>> scenes() {
        return R.ok(opsQueryService.scenes(currentUserId()));
    }

    /** 实时值（SSE 不可用时前端轮询此接口兜底） */
    @SaCheckPermission("indicator:realtime:list")
    @GetMapping("/realtime/values")
    @Operation(summary = "实时值（SSE 不可用时轮询兜底）")
    public R<List<IndRealtimeItem>> realtime() {
        return R.ok(opsQueryService.realtime());
    }

    /** 采集接入情况 */
    @SaCheckPermission("indicator:ops:query")
    @GetMapping("/ops/ingest")
    @Operation(summary = "采集接入情况")
    public R<List<IndOpsIngestRow>> opsIngest() {
        return R.ok(opsQueryService.opsIngest());
    }

    /** 血缘溯源轨迹 */
    @SaCheckPermission("indicator:ops:query")
    @GetMapping("/ops/trace")
    @Operation(summary = "血缘溯源轨迹")
    public R<List<IndOpsTraceRow>> opsTrace() {
        return R.ok(opsQueryService.opsTrace());
    }

    /** 责任人清单 */
    @SaCheckPermission("indicator:ops:query")
    @GetMapping("/meta/users")
    @Operation(summary = "责任人清单")
    public R<List<IndMetaUser>> metaUsers() {
        return R.ok(opsQueryService.metaUsers());
    }

    /** 操作日志 */
    @SaCheckPermission("indicator:ops:query")
    @GetMapping("/meta/logs")
    @Operation(summary = "操作日志")
    public R<List<IndMetaLog>> metaLogs() {
        return R.ok(opsQueryService.metaLogs());
    }

    /** 可用通知渠道 */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/meta/notify-channels")
    @Operation(summary = "可用通知渠道")
    public R<List<IndNotifyChannel>> notifyChannels() {
        return R.ok(opsQueryService.notifyChannels());
    }

    /** 首页汇总 */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/home/summary")
    @Operation(summary = "首页汇总")
    public R<IndHomeSummary> homeSummary() {
        return R.ok(opsQueryService.homeSummary());
    }

    /** 通知公告 */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/notices")
    @Operation(summary = "通知公告")
    public R<List<IndNoticeItem>> notices() {
        return R.ok(opsQueryService.notices());
    }

    /** 待办聚合 */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/todos")
    @Operation(summary = "待办聚合")
    public R<List<IndTodoItem>> todos() {
        return R.ok(opsQueryService.todos());
    }

    /** 当前用户的订阅 */
    @SaCheckPermission("indicator:subscription:list")
    @GetMapping("/subscriptions")
    @Operation(summary = "当前用户的订阅")
    public R<List<IndSubscription>> subscriptions() {
        return R.ok(opsQueryService.subscriptions(currentUserId()));
    }

    /** 目标行（plan 恰好 12 项） */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/targets")
    @Operation(summary = "目标行（plan 恰好 12 项）")
    public R<List<IndTargetRow>> targets() {
        return R.ok(indicatorQueryService.targets());
    }

    /** 告警元监控（precision/recall/falseRate/coverage/missed/detected） */
    @SaCheckPermission("indicator:alert:meta:query")
    @GetMapping("/alert/meta")
    @Operation(summary = "告警元监控（精准率、召回率、误报率、覆盖率等）")
    public R<IndAlertMeta> alertMeta() {
        return R.ok(governanceQueryService.alertMeta());
    }

    /** 当前登录用户 id；未登录返回 null（演示态按无关注处理） */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            // 未登录时按「无关注 / 无订阅」处理，不报错阻断读端点
            return null;
        }
    }
}
