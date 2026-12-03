package org.flowengine.web.report;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.report.dto.ReportDesignRequestDTO;
import org.flowengine.application.report.dto.ReportDesignResponseDTO;
import org.flowengine.application.report.service.ReportDesignApplicationService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 报表设计器控制器
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/report/design")
@Tag(name = "报表设计器管理", description = "报表设计器管理接口")
@SaCheckLogin
public class ReportDesignController {

    private final ReportDesignApplicationService reportDesignApplicationService;

    /**
     * 创建报表
     */
    @PostMapping
    @Operation(summary = "创建报表", description = "创建一个新的报表设计")
    public R<ReportDesignResponseDTO> createReport(@Validated @RequestBody ReportDesignRequestDTO request) {
        Long userId = getCurrentUserId();
        ReportDesignResponseDTO result = reportDesignApplicationService.createReport(request, userId);
        return R.ok(result);
    }

    /**
     * 更新报表
     */
    @PutMapping("/{reportId}")
    @Operation(summary = "更新报表", description = "更新报表信息")
    public R<ReportDesignResponseDTO> updateReport(
            @Parameter(description = "报表ID") @PathVariable Long reportId,
            @Validated @RequestBody ReportDesignRequestDTO request) {
        request.setReportId(reportId);
        Long userId = getCurrentUserId();
        ReportDesignResponseDTO result = reportDesignApplicationService.updateReport(request, userId);
        return R.ok(result);
    }

    /**
     * 查询报表详情
     */
    @GetMapping("/{reportId}")
    @Operation(summary = "查询报表详情", description = "根据ID查询报表详情")
    public R<ReportDesignResponseDTO> getById(
            @Parameter(description = "报表ID") @PathVariable Long reportId) {
        ReportDesignResponseDTO result = reportDesignApplicationService.getById(reportId);
        return R.ok(result);
    }

    /**
     * 根据编码查询报表
     */
    @GetMapping("/code/{reportCode}")
    @Operation(summary = "根据编码查询报表", description = "根据报表编码查询报表")
    public R<ReportDesignResponseDTO> getByCode(
            @Parameter(description = "报表编码") @PathVariable String reportCode) {
        ReportDesignResponseDTO result = reportDesignApplicationService.getByCode(reportCode);
        return R.ok(result);
    }

    /**
     * 分页查询报表列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询报表", description = "分页查询报表列表")
    public R<List<ReportDesignResponseDTO>> queryByPage(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "分类ID") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword) {
        List<ReportDesignResponseDTO> result = reportDesignApplicationService.queryByPage(page, pageSize, categoryId, keyword);
        return R.ok(result);
    }

    /**
     * 查询用户创建的报表
     */
    @GetMapping("/my")
    @Operation(summary = "查询我的报表", description = "查询当前用户创建的报表")
    public R<List<ReportDesignResponseDTO>> queryMyReports() {
        Long userId = getCurrentUserId();
        List<ReportDesignResponseDTO> result = reportDesignApplicationService.queryByCreateBy(userId);
        return R.ok(result);
    }

    /**
     * 查询公开报表
     */
    @GetMapping("/public")
    @Operation(summary = "查询公开报表", description = "查询公开访问的报表列表")
    public R<List<ReportDesignResponseDTO>> queryPublicReports(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize) {
        List<ReportDesignResponseDTO> result = reportDesignApplicationService.queryPublicReports(page, pageSize);
        return R.ok(result);
    }

    /**
     * 发布报表
     */
    @PostMapping("/{reportId}/publish")
    @Operation(summary = "发布报表", description = "将报表从草稿状态发布")
    public R<ReportDesignResponseDTO> publishReport(
            @Parameter(description = "报表ID") @PathVariable Long reportId) {
        Long userId = getCurrentUserId();
        ReportDesignResponseDTO result = reportDesignApplicationService.publishReport(reportId, userId);
        return R.ok(result);
    }

    /**
     * 归档报表
     */
    @PostMapping("/{reportId}/archive")
    @Operation(summary = "归档报表", description = "将已发布的报表归档")
    public R<ReportDesignResponseDTO> archiveReport(
            @Parameter(description = "报表ID") @PathVariable Long reportId) {
        Long userId = getCurrentUserId();
        ReportDesignResponseDTO result = reportDesignApplicationService.archiveReport(reportId, userId);
        return R.ok(result);
    }

    /**
     * 删除报表
     */
    @DeleteMapping("/{reportId}")
    @Operation(summary = "删除报表", description = "删除报表")
    public R<Boolean> deleteReport(
            @Parameter(description = "报表ID") @PathVariable Long reportId) {
        // R2-F-12：删除带归属校验（服务层比对 createBy / 管理员）
        boolean result = reportDesignApplicationService.deleteReport(reportId, getCurrentUserId());
        return R.ok(result);
    }

    /**
     * 批量删除报表
     */
    @DeleteMapping("/batch")
    @Operation(summary = "批量删除报表", description = "批量删除报表")
    public R<Integer> deleteReports(
            @Parameter(description = "报表ID列表") @RequestBody List<Long> reportIds) {
        // R2-F-12：批量删除逐条归属校验（服务层比对 createBy / 管理员）
        int result = reportDesignApplicationService.deleteReports(reportIds, getCurrentUserId());
        return R.ok(result);
    }

    /**
     * 复制报表
     */
    @PostMapping("/{reportId}/copy")
    @Operation(summary = "复制报表", description = "复制现有报表创建新报表")
    public R<ReportDesignResponseDTO> copyReport(
            @Parameter(description = "源报表ID") @PathVariable Long reportId,
            @Parameter(description = "新报表名称") @RequestParam String newName) {
        Long userId = getCurrentUserId();
        ReportDesignResponseDTO result = reportDesignApplicationService.copyReport(reportId, newName, userId);
        return R.ok(result);
    }

    /**
     * 访问报表（增加访问次数）
     */
    @PostMapping("/{reportId}/access")
    @Operation(summary = "访问报表", description = "记录报表访问，增加访问次数")
    public R<Void> accessReport(
            @Parameter(description = "报表ID") @PathVariable Long reportId) {
        reportDesignApplicationService.accessReport(reportId);
        return R.ok();
    }

    /**
     * 检查报表名称是否存在
     */
    @GetMapping("/check/name")
    @Operation(summary = "检查报表名称", description = "检查报表名称是否已存在")
    public R<Boolean> checkReportName(
            @Parameter(description = "报表名称") @RequestParam String reportName,
            @Parameter(description = "排除的报表ID") @RequestParam(required = false) Long excludeId) {
        boolean result = reportDesignApplicationService.existsByName(reportName, excludeId);
        return R.ok(result);
    }

    /**
     * 检查报表编码是否存在
     */
    @GetMapping("/check/code")
    @Operation(summary = "检查报表编码", description = "检查报表编码是否已存在")
    public R<Boolean> checkReportCode(
            @Parameter(description = "报表编码") @RequestParam String reportCode,
            @Parameter(description = "排除的报表ID") @RequestParam(required = false) Long excludeId) {
        boolean result = reportDesignApplicationService.existsByCode(reportCode, excludeId);
        return R.ok(result);
    }

    /**
     * 获取当前登录用户ID
     */
    private Long getCurrentUserId() {
        try {
            return Long.valueOf(StpUtil.getLoginId().toString());
        } catch (Exception e) {
            return 1L; // 默认用户ID
        }
    }
}