package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.application.service.StatApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 统计看板接口（方案 §4 M8，S4 交付项）。
 *
 * <p>20261010-chenweihua：所有端点都是<b>纯读</b>且<b>幂等</b>，统一用 GET，
 * 不用 POST —— 看板会被前端定时刷新，POST 会被某些网关的幂等策略重复执行，
 * 也会让日志里灌满看不出区别的"写"请求。
 *
 * <p>{@code deptId} 是团队切换与组织下钻的<b>唯一</b>开关：不传即全公司视角，
 * 传了即该部门视角。刻意不提供「多部门 OR」的入参——那会让「这个数字覆盖了谁」
 * 变成一个需要展开参数才能回答的问题。
 *
 * <p>权限：查询用 {@code okr:stat:query}，导出用 {@code okr:stat:export}。
 * 导出单列是因为导出会把全周期明细带出系统，与「看一眼看板」的风险等级不同。
 */
@Slf4j
@RestController("okrStatController")
@RequestMapping("/okr/stat")
@RequiredArgsConstructor
public class StatController {

    private final StatApplicationService statService;

    /**
     * 雷达图数据（五维度）。
     *
     * @param cycleId 周期 id
     * @param deptId  部门 id，不传为全量
     */
    @SaCheckPermission("okr:stat:query")
    @GetMapping("/radar")
    public R<StatApplicationService.RadarData> radar(@RequestParam Long cycleId,
                                                    @RequestParam(required = false) Long deptId) {
        return R.ok(statService.radar(cycleId, deptId));
    }

    /**
     * 达成分布（三档 + 未评分）。
     */
    @SaCheckPermission("okr:stat:query")
    @GetMapping("/distribution")
    public R<Map<String, Integer>> distribution(@RequestParam Long cycleId,
                                                @RequestParam(required = false) Long deptId) {
        return R.ok(statService.distribution(cycleId, deptId));
    }

    /**
     * 质量分析（信心度分布 + 未了结阻塞）。
     */
    @SaCheckPermission("okr:stat:query")
    @GetMapping("/quality")
    public R<StatApplicationService.QualityData> quality(@RequestParam Long cycleId,
                                                        @RequestParam(required = false) Long deptId) {
        return R.ok(statService.quality(cycleId, deptId));
    }

    /**
     * 对齐树（目标父子层级 + 每层 KR 加权进度）。
     */
    @SaCheckPermission("okr:stat:query")
    @GetMapping("/alignmentTree")
    public R<List<StatApplicationService.AlignmentNode>> alignmentTree(@RequestParam Long cycleId) {
        return R.ok(statService.alignmentTree(cycleId));
    }

    /**
     * 看板汇总（20261104-chenweihua 联调补端点）。
     * 返回目标数/KR 数/三档信心度/平均分，供 Dashboard 顶部一眼展示。
     */
    @SaCheckPermission("okr:stat:query")
    @GetMapping("/summary")
    public R<StatApplicationService.SummaryData> summary(@RequestParam Long cycleId,
                                                        @RequestParam(required = false) Long deptId) {
        return R.ok(statService.summary(cycleId, deptId));
    }

    /**
     * 跨周期趋势（20261110-chenweihua，「周期统计图」需求）。
     * GET /okr/stat/trend?deptId=&limit= → 按周期开始日期<b>升序</b>的最近 limit 个周期。
     *
     * <p>与上面五个查询端点的差别只在横轴：这里是「周期」，那里是「KR」。
     * 每个点的数字由 summary 与 radar 逐周期算出，因此同一个周期在趋势图上的达成率、
     * 平均分、未了结阻塞数与单独查看该周期时<b>完全一致</b>（口径只有一份实现）。
     *
     * <p>draft / active / archived 全部状态都出点，趋势线不因归档而断裂；
     * 无评分的周期 avgScore 为 null、无数据的比率为 null，前端按「缺点」画而不是按 0 画。
     *
     * @param deptId 部门筛选，不传即全量（与 summary / radar 同一套数据权限处理）
     * @param limit  周期数，默认 8，上限 24
     */
    @SaCheckPermission("okr:stat:query")
    @GetMapping("/trend")
    public R<List<StatApplicationService.CycleTrendRow>> trend(
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) Integer limit) {
        return R.ok(statService.cycleTrend(deptId, limit));
    }

    /**
     * 目标逐周进度曲线（20261110-chenweihua，「周期统计图」需求）。
     * GET /okr/stat/objectiveTrend?objectiveId= → 该目标所属周期内逐周的目标加权进度。
     *
     * <p>每周只喂「截至该周（含）每条 KR 最后一次周卡写入的值」，加权算法复用目标当前进度
     * 那套口径，故曲线末点与该目标详情页的进度对得上。
     * 该周之前一条周卡都没有 → progress 为 null（不是 0）；晚于今天的周次不出点。
     *
     * @param objectiveId 目标 id
     */
    @SaCheckPermission("okr:stat:query")
    @GetMapping("/objectiveTrend")
    public R<List<StatApplicationService.WeeklyProgressRow>> objectiveTrend(@RequestParam Long objectiveId) {
        return R.ok(statService.objectiveWeeklyTrend(objectiveId));
    }

    /**
     * 评分表导出（方案 §4 M8「导出」）。
     *
     * <p>20261010-chenweihua：单独权限 {@code okr:stat:export}。
     * 返回明细行而非文件流——文件格式（Excel/CSV）是前端与运维的选择，
     * 后端只负责把「算好的口径」吐出来，避免后端硬编码一种格式后
     * 改格式要动后端。
     */
    @SaCheckPermission("okr:stat:export")
    @GetMapping("/export")
    public R<List<Map<String, Object>>> export(@RequestParam Long cycleId,
                                              @RequestParam(required = false) Long deptId) {
        return R.ok(statService.exportRows(cycleId, deptId));
    }
}
