package org.flowengine.formanalysis.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.formanalysis.application.dto.TrendAnalysisRequestDTO;
import org.flowengine.formanalysis.application.dto.TrendAnalysisVO;
import org.flowengine.formanalysis.application.service.TrendAnalysisApplicationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 趋势分析 Controller
 *
 * 表单分析模块：趋势分析 HTTP 接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "趋势分析管理", description = "趋势分析相关接口")
@RequestMapping("/formAnalysis/trend")
@SaCheckLogin
public class TrendAnalysisController {

    private final TrendAnalysisApplicationService trendAnalysisService;

    @Operation(summary = "创建趋势分析", description = "创建新的趋势分析配置")
    @PostMapping("/create")
    public R<TrendAnalysisVO> createTrend(@Valid @RequestBody TrendAnalysisRequestDTO request) {
        String userId = LoginHelper.getUserIdStr();
        TrendAnalysisVO result = trendAnalysisService.createTrend(request, userId);
        return R.ok(result);
    }

    @Operation(summary = "更新趋势分析", description = "更新已存在的趋势分析配置")
    @PutMapping("/update")
    public R<TrendAnalysisVO> updateTrend(@Valid @RequestBody TrendAnalysisRequestDTO request) {
        String userId = LoginHelper.getUserIdStr();
        TrendAnalysisVO result = trendAnalysisService.updateTrend(request, userId);
        return R.ok(result);
    }

    @Operation(summary = "删除趋势分析", description = "删除指定的趋势分析")
    @DeleteMapping("/delete/{id}")
    public R<Void> deleteTrend(
            @Parameter(description = "趋势分析ID") @PathVariable Long id) {
        // R2-F-20：删除校验 owner/管理员（服务层）
        trendAnalysisService.deleteTrend(id, LoginHelper.getUserIdStr());
        return R.ok();
    }

    @Operation(summary = "获取趋势分析详情", description = "根据ID获取趋势分析详细信息")
    @GetMapping("/detail/{id}")
    public R<TrendAnalysisVO> getTrendById(
            @Parameter(description = "趋势分析ID") @PathVariable Long id) {
        TrendAnalysisVO result = trendAnalysisService.getTrendById(id);
        return R.ok(result);
    }

    @Operation(summary = "查询趋势分析列表", description = "分页查询趋势分析列表")
    @GetMapping("/list")
    public R<Map<String, Object>> listTrends(
            @Parameter(description = "表单ID") @RequestParam(required = false) Integer formId,
            @Parameter(description = "指标ID") @RequestParam(required = false) Integer indicatorId,
            @Parameter(description = "时间维度") @RequestParam(required = false) String timeDimension,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        String userId = LoginHelper.getUserIdStr();
        TrendAnalysisRequestDTO request = TrendAnalysisRequestDTO.builder()
                .formId(formId)
                .indicatorId(indicatorId)
                .timeDimension(timeDimension)
                .pageNo(pageNo)
                .pageSize(pageSize)
                .build();
        List<TrendAnalysisVO> list = trendAnalysisService.listTrends(request, userId);
        long count = trendAnalysisService.countTrends(request, userId);
        return R.ok(Map.of("list", list, "count", count, "pageNo", pageNo, "pageSize", pageSize));
    }

    @Operation(summary = "获取趋势图表数据", description = "获取趋势分析的图表数据")
    @GetMapping("/chart")
    public R<Map<String, Object>> getTrendChartData(
            @Parameter(description = "表单ID") @RequestParam Integer formId,
            @Parameter(description = "时间维度") @RequestParam String timeDimension,
            @Parameter(description = "开始时间") @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        Map<String, Object> result = trendAnalysisService.getTrendChartData(formId,
                timeDimension, startTime, endTime);
        return R.ok(result);
    }

    @Operation(summary = "获取多指标趋势对比", description = "对比多个指标的趋势数据")
    @GetMapping("/compare/multi")
    public R<Map<String, Object>> getMultiIndicatorComparison(
            @Parameter(description = "指标ID列表") @RequestParam List<Integer> indicatorIds,
            @Parameter(description = "时间维度") @RequestParam String timeDimension,
            @Parameter(description = "开始时间") @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        Map<String, Object> result = trendAnalysisService.getMultiIndicatorComparison(indicatorIds,
                timeDimension, startTime, endTime);
        return R.ok(result);
    }

    @Operation(summary = "获取趋势异常数据", description = "获取趋势分析中的异常数据")
    @GetMapping("/anomalies")
    public R<List<TrendAnalysisVO>> getAnomalyTrends(
            @Parameter(description = "表单ID") @RequestParam Integer formId,
            @Parameter(description = "阈值") @RequestParam(required = false, defaultValue = "20.0") Double threshold) {
        List<TrendAnalysisVO> result = trendAnalysisService.getAnomalyTrends(formId, threshold);
        return R.ok(result);
    }

    @Operation(summary = "趋势对比分析", description = "对比不同时期的趋势数据")
    @GetMapping("/compare")
    public R<Map<String, Object>> compareTrends(
            @Parameter(description = "表单ID") @RequestParam Integer formId,
            @Parameter(description = "当前开始时间") @RequestParam
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime currentStart,
            @Parameter(description = "当前结束时间") @RequestParam
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime currentEnd,
            @Parameter(description = "对比开始时间") @RequestParam
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime compareStart,
            @Parameter(description = "对比结束时间") @RequestParam
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime compareEnd) {
        Map<String, Object> result = trendAnalysisService.compareTrends(formId,
                currentStart, currentEnd, compareStart, compareEnd);
        return R.ok(result);
    }

    @Operation(summary = "生成趋势报告", description = "生成指定时间范围的趋势报告")
    @GetMapping("/report")
    public R<Map<String, Object>> generateTrendReport(
            @Parameter(description = "表单ID") @RequestParam Integer formId,
            @Parameter(description = "时间维度") @RequestParam String timeDimension,
            @Parameter(description = "开始时间") @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        Map<String, Object> result = trendAnalysisService.generateTrendReport(formId,
                timeDimension, startTime, endTime);
        return R.ok(result);
    }

    @Operation(summary = "关注/取消关注趋势分析", description = "切换趋势分析的收藏状态")
    @PostMapping("/follow/{id}")
    public R<Boolean> toggleFollow(
            @Parameter(description = "趋势分析ID") @PathVariable Long id) {
        String userId = LoginHelper.getUserIdStr();
        boolean result = trendAnalysisService.toggleTrendFollow(id, userId);
        return R.ok(result);
    }
}