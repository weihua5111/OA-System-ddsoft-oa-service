package org.flowengine.formanalysis.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.formanalysis.application.dto.IndicatorConfigRequestDTO;
import org.flowengine.formanalysis.application.dto.IndicatorConfigVO;
import org.flowengine.formanalysis.application.dto.IndicatorOverviewVO;
import org.flowengine.formanalysis.application.service.IndicatorConfigApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 指标配置 Controller
 *
 * 表单分析模块：指标配置 HTTP 接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "指标配置管理", description = "指标配置相关接口")
@RequestMapping("/formAnalysis/indicator")
@SaCheckLogin
public class IndicatorConfigController {

    private final IndicatorConfigApplicationService indicatorConfigService;

    @Operation(summary = "创建指标配置", description = "创建新的指标配置")
    @PostMapping("/create")
    public R<IndicatorConfigVO> createIndicator(@Valid @RequestBody IndicatorConfigRequestDTO request) {
        String userId = LoginHelper.getUserIdStr();
        IndicatorConfigVO result = indicatorConfigService.createIndicator(request, userId);
        return R.ok(result);
    }

    @Operation(summary = "更新指标配置", description = "更新已存在的指标配置")
    @PutMapping("/update")
    public R<IndicatorConfigVO> updateIndicator(@Valid @RequestBody IndicatorConfigRequestDTO request) {
        String userId = LoginHelper.getUserIdStr();
        IndicatorConfigVO result = indicatorConfigService.updateIndicator(request, userId);
        return R.ok(result);
    }

    @Operation(summary = "删除指标配置", description = "删除指定的指标配置")
    @DeleteMapping("/delete/{id}")
    public R<Void> deleteIndicator(
            @Parameter(description = "指标配置ID") @PathVariable Long id) {
        // R2-F-20：删除校验 owner/管理员（服务层）
        indicatorConfigService.deleteIndicator(id, LoginHelper.getUserIdStr());
        return R.ok();
    }

    @Operation(summary = "获取指标配置详情", description = "根据ID获取指标配置详细信息")
    @GetMapping("/detail/{id}")
    public R<IndicatorConfigVO> getIndicatorById(
            @Parameter(description = "指标配置ID") @PathVariable Long id) {
        IndicatorConfigVO result = indicatorConfigService.getIndicatorById(id);
        return R.ok(result);
    }

    @Operation(summary = "根据表单ID获取指标列表", description = "获取指定表单下的所有指标配置")
    @GetMapping("/list/byFormId")
    public R<List<IndicatorConfigVO>> listIndicatorsByFormId(
            @Parameter(description = "表单ID") @RequestParam Integer formId) {
        String userId = LoginHelper.getUserIdStr();
        List<IndicatorConfigVO> result = indicatorConfigService.listIndicatorsByFormId(formId, userId);
        return R.ok(result);
    }

    @Operation(summary = "查询指标配置列表", description = "分页查询指标配置列表")
    @GetMapping("/list")
    public R<Map<String, Object>> listIndicators(
            @Parameter(description = "表单ID") @RequestParam(required = false) Integer formId,
            @Parameter(description = "分类ID") @RequestParam(required = false) String categoryId,
            @Parameter(description = "预警状态") @RequestParam(required = false) String warningStatus,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        String userId = LoginHelper.getUserIdStr();
        IndicatorConfigRequestDTO request = IndicatorConfigRequestDTO.builder()
                .formId(formId)
                .categoryId(categoryId)
                .warningStatus(warningStatus)
                .pageNo(pageNo)
                .pageSize(pageSize)
                .build();
        List<IndicatorConfigVO> list = indicatorConfigService.listIndicators(request, userId);
        long count = indicatorConfigService.countIndicators(request, userId);
        return R.ok(Map.of("list", list, "count", count, "pageNo", pageNo, "pageSize", pageSize));
    }

    @Operation(summary = "配置预警规则", description = "配置指标的预警阈值和规则")
    @PostMapping("/warning/config")
    public R<IndicatorConfigVO> configureWarning(
            @Parameter(description = "指标配置ID") @RequestParam Long id,
            @Parameter(description = "预警阈值") @RequestParam(required = false) Double threshold,
            @Parameter(description = "预警规则: gt/lt/eq/between") @RequestParam(required = false) String rule,
            @Parameter(description = "通知方式") @RequestParam(required = false) String notifyTypes) {
        // R2-F-20：预警配置校验 owner/管理员（服务层）
        IndicatorConfigVO result = indicatorConfigService.configureWarning(id, threshold, rule, notifyTypes, LoginHelper.getUserIdStr());
        return R.ok(result);
    }

    @Operation(summary = "关注/取消关注指标", description = "切换指标的收藏状态")
    @PostMapping("/follow/{id}")
    public R<Boolean> toggleFollow(
            @Parameter(description = "指标配置ID") @PathVariable Long id) {
        String userId = LoginHelper.getUserIdStr();
        boolean result = indicatorConfigService.toggleIndicatorFollow(id, userId);
        return R.ok(result);
    }

    @Operation(summary = "配置指标权限", description = "配置指标的访问权限")
    @PostMapping("/permission/config")
    public R<IndicatorConfigVO> configurePermission(
            @Parameter(description = "指标配置ID") @RequestParam Long id,
            @Parameter(description = "权限类型: public/department/private") @RequestParam String permissionType,
            @Parameter(description = "可见部门ID列表") @RequestParam(required = false) List<Long> deptIds,
            @Parameter(description = "可见用户ID列表") @RequestParam(required = false) List<String> userIds) {
        // R2-F-20：改写可见范围校验 owner/管理员（服务层）
        IndicatorConfigVO result = indicatorConfigService.configurePermission(id, permissionType,
                deptIds, userIds, LoginHelper.getUserIdStr());
        return R.ok(result);
    }

    @Operation(summary = "计算预警状态", description = "根据当前值计算指标预警状态")
    @GetMapping("/warning/status")
    public R<String> calculateWarningStatus(
            @Parameter(description = "指标配置ID") @RequestParam Long id,
            @Parameter(description = "当前值") @RequestParam Double currentValue) {
        String status = indicatorConfigService.calculateWarningStatus(id, currentValue);
        return R.ok("success", status);
    }

    @Operation(summary = "批量计算预警状态", description = "批量根据当前值计算指标预警状态")
    @PostMapping("/warning/status/batch")
    public R<List<IndicatorConfigVO>> batchCalculateWarningStatus(
            @Parameter(description = "指标配置ID列表") @RequestBody Map<String, Object> request) {
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) request.get("ids");
        @SuppressWarnings("unchecked")
        List<Double> values = (List<Double>) request.get("values");
        List<IndicatorConfigVO> result = indicatorConfigService.batchCalculateWarningStatus(ids, values);
        return R.ok(result);
    }

    @Operation(summary = "获取关注的指标列表", description = "获取当前用户关注的指标列表")
    @GetMapping("/followed/list")
    public R<List<IndicatorConfigVO>> getFollowedIndicators() {
        String userId = LoginHelper.getUserIdStr();
        List<IndicatorConfigVO> result = indicatorConfigService.getFollowedIndicators(userId);
        return R.ok(result);
    }

    @Operation(summary = "获取可访问的指标列表", description = "获取当前用户可访问的指标列表")
    @GetMapping("/accessible/list")
    public R<List<IndicatorConfigVO>> getAccessibleIndicators(
            @Parameter(description = "部门ID列表") @RequestParam(required = false) List<Long> deptIds) {
        String userId = LoginHelper.getUserIdStr();
        List<IndicatorConfigVO> result = indicatorConfigService.getAccessibleIndicators(userId, deptIds);
        return R.ok(result);
    }

    @Operation(summary = "获取指标统计汇总", description = "获取指标统计汇总数据")
    @GetMapping("/overview")
    public R<IndicatorOverviewVO> getIndicatorOverview(
            @Parameter(description = "分类ID") @RequestParam(required = false) String categoryId,
            @Parameter(description = "预警状态") @RequestParam(required = false) String warningStatus) {
        String userId = LoginHelper.getUserIdStr();
        IndicatorOverviewVO result = indicatorConfigService.getIndicatorOverview(categoryId,
                warningStatus, userId);
        return R.ok(result);
    }
}