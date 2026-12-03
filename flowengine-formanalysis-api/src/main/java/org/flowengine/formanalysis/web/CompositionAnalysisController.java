package org.flowengine.formanalysis.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.formanalysis.application.dto.CompositionAnalysisRequestDTO;
import org.flowengine.formanalysis.application.dto.CompositionAnalysisVO;
import org.flowengine.formanalysis.application.service.CompositionAnalysisApplicationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 组成分析 Controller
 *
 * 表单分析模块：组成分析 HTTP 接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "组成分析管理", description = "组成分析相关接口")
@RequestMapping("/formAnalysis/composition")
@SaCheckLogin
public class CompositionAnalysisController {

    private final CompositionAnalysisApplicationService compositionService;

    @Operation(summary = "创建组成分析", description = "创建新的组成分析配置")
    @PostMapping("/create")
    public R<CompositionAnalysisVO> createComposition(@Valid @RequestBody CompositionAnalysisRequestDTO request) {
        String userId = LoginHelper.getUserIdStr();
        CompositionAnalysisVO result = compositionService.createComposition(request, userId);
        return R.ok(result);
    }

    @Operation(summary = "更新组成分析", description = "更新已存在的组成分析配置")
    @PutMapping("/update")
    public R<CompositionAnalysisVO> updateComposition(@Valid @RequestBody CompositionAnalysisRequestDTO request) {
        String userId = LoginHelper.getUserIdStr();
        CompositionAnalysisVO result = compositionService.updateComposition(request, userId);
        return R.ok(result);
    }

    @Operation(summary = "删除组成分析", description = "删除指定的组成分析")
    @DeleteMapping("/delete/{id}")
    public R<Void> deleteComposition(
            @Parameter(description = "组成分析ID") @PathVariable Long id) {
        // R2-F-20：删除校验 owner/管理员（服务层）
        compositionService.deleteComposition(id, LoginHelper.getUserIdStr());
        return R.ok();
    }

    @Operation(summary = "获取组成分析详情", description = "根据ID获取组成分析详细信息")
    @GetMapping("/detail/{id}")
    public R<CompositionAnalysisVO> getCompositionById(
            @Parameter(description = "组成分析ID") @PathVariable Long id) {
        CompositionAnalysisVO result = compositionService.getCompositionById(id);
        return R.ok(result);
    }

    @Operation(summary = "查询组成分析列表", description = "分页查询组成分析列表")
    @GetMapping("/list")
    public R<Map<String, Object>> listCompositions(
            @Parameter(description = "表单ID") @RequestParam(required = false) Integer formId,
            @Parameter(description = "报表ID") @RequestParam(required = false) Integer reportId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        String userId = LoginHelper.getUserIdStr();
        CompositionAnalysisRequestDTO request = CompositionAnalysisRequestDTO.builder()
                .formId(formId)
                .reportId(reportId)
                .pageNo(pageNo)
                .pageSize(pageSize)
                .build();
        List<CompositionAnalysisVO> list = compositionService.listCompositions(request, userId);
        long count = compositionService.countCompositions(request, userId);
        return R.ok(Map.of("list", list, "count", count, "pageNo", pageNo, "pageSize", pageSize));
    }

    @Operation(summary = "获取饼图数据", description = "获取组成分析的饼图展示数据")
    @GetMapping("/chart/pie/{id}")
    public R<List<Map<String, Object>>> getPieChartData(
            @Parameter(description = "组成分析ID") @PathVariable Long id) {
        List<Map<String, Object>> result = compositionService.getPieChartData(id);
        return R.ok(result);
    }

    @Operation(summary = "获取柱状图数据", description = "获取组成分析的柱状图展示数据")
    @GetMapping("/chart/bar/{id}")
    public R<Map<String, Object>> getBarChartData(
            @Parameter(description = "组成分析ID") @PathVariable Long id) {
        Map<String, Object> result = compositionService.getBarChartData(id);
        return R.ok(result);
    }

    @Operation(summary = "获取占比分布", description = "获取组成分析的占比分布数据")
    @GetMapping("/distribution/{id}")
    public R<Map<String, Double>> getDistribution(
            @Parameter(description = "组成分析ID") @PathVariable Long id) {
        Map<String, Double> result = compositionService.getDistribution(id);
        return R.ok(result);
    }

    @Operation(summary = "分析维度分布", description = "分析指定维度的分布情况")
    @GetMapping("/dimension/analyze")
    public R<Map<String, Object>> analyzeDimensionDistribution(
            @Parameter(description = "表单ID") @RequestParam Integer formId,
            @Parameter(description = "分析维度") @RequestParam String dimension,
            @Parameter(description = "开始时间") @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        Map<String, Object> result = compositionService.analyzeDimensionDistribution(formId,
                dimension, startTime, endTime);
        return R.ok(result);
    }

    @Operation(summary = "获取组成分析汇总", description = "获取表单的组成分析汇总数据")
    @GetMapping("/summary")
    public R<Map<String, Object>> getCompositionSummary(
            @Parameter(description = "表单ID") @RequestParam Integer formId) {
        Map<String, Object> result = compositionService.getCompositionSummary(formId);
        return R.ok(result);
    }

    @Operation(summary = "合并小分组", description = "将小于指定占比的分组归入'其他'")
    @PostMapping("/merge/groups/{id}")
    public R<CompositionAnalysisVO> mergeSmallGroups(
            @Parameter(description = "组成分析ID") @PathVariable Long id,
            @Parameter(description = "最小占比(百分比)") @RequestParam(defaultValue = "5.0") Double minPercentage) {
        // R2-F-20：合并小分组写操作校验 owner/管理员（服务层）
        CompositionAnalysisVO result = compositionService.mergeSmallGroups(id, minPercentage, LoginHelper.getUserIdStr());
        return R.ok(result);
    }
}