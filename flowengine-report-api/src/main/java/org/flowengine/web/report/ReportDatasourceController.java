package org.flowengine.web.report;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.report.dto.ReportDatasourceRequestDTO;
import org.flowengine.application.report.dto.ReportDatasourceResponseDTO;
import org.flowengine.application.report.service.ReportDatasourceApplicationService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 报表数据源控制器
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/report/datasource")
@Tag(name = "报表数据源管理", description = "报表数据源管理接口")
@SaCheckLogin
public class ReportDatasourceController {

    private final ReportDatasourceApplicationService reportDatasourceApplicationService;

    /**
     * 创建数据源
     */
    @PostMapping
    @Operation(summary = "创建数据源", description = "创建一个新的报表数据源")
    public R<ReportDatasourceResponseDTO> createDatasource(@Validated @RequestBody ReportDatasourceRequestDTO request) {
        Long userId = getCurrentUserId();
        ReportDatasourceResponseDTO result = reportDatasourceApplicationService.createDatasource(request, userId);
        return R.ok(result);
    }

    /**
     * 更新数据源
     */
    @PutMapping("/{datasourceId}")
    @Operation(summary = "更新数据源", description = "更新数据源信息")
    public R<ReportDatasourceResponseDTO> updateDatasource(
            @Parameter(description = "数据源ID") @PathVariable Long datasourceId,
            @Validated @RequestBody ReportDatasourceRequestDTO request) {
        request.setDatasourceId(datasourceId);
        Long userId = getCurrentUserId();
        ReportDatasourceResponseDTO result = reportDatasourceApplicationService.updateDatasource(request, userId);
        return R.ok(result);
    }

    /**
     * 查询数据源详情
     */
    @GetMapping("/{datasourceId}")
    @Operation(summary = "查询数据源详情", description = "根据ID查询数据源详情")
    public R<ReportDatasourceResponseDTO> getById(
            @Parameter(description = "数据源ID") @PathVariable Long datasourceId) {
        // R2-F-11：详情读取带归属校验（服务层比对 createBy / 管理员）
        ReportDatasourceResponseDTO result = reportDatasourceApplicationService.getById(datasourceId, getCurrentUserId());
        return R.ok(result);
    }

    /**
     * 查询所有启用的数据源
     */
    @GetMapping("/enabled")
    @Operation(summary = "查询启用的数据源", description = "查询所有已启用的数据源")
    public R<List<ReportDatasourceResponseDTO>> getAllEnabled() {
        List<ReportDatasourceResponseDTO> result = reportDatasourceApplicationService.getAllEnabled();
        return R.ok(result);
    }

    /**
     * 查询所有数据源
     */
    @GetMapping("/list")
    @Operation(summary = "查询所有数据源", description = "分页查询所有数据源")
    public R<List<ReportDatasourceResponseDTO>> getAll(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword) {
        List<ReportDatasourceResponseDTO> result = reportDatasourceApplicationService.queryByPage(page, pageSize, keyword);
        return R.ok(result);
    }

    /**
     * 根据类型查询数据源
     */
    @GetMapping("/type/{datasourceType}")
    @Operation(summary = "根据类型查询数据源", description = "根据数据源类型查询数据源")
    public R<List<ReportDatasourceResponseDTO>> getByType(
            @Parameter(description = "数据源类型") @PathVariable String datasourceType) {
        List<ReportDatasourceResponseDTO> result = reportDatasourceApplicationService.getByType(datasourceType);
        return R.ok(result);
    }

    /**
     * 删除数据源
     */
    @DeleteMapping("/{datasourceId}")
    @Operation(summary = "删除数据源", description = "删除数据源")
    public R<Boolean> deleteDatasource(
            @Parameter(description = "数据源ID") @PathVariable Long datasourceId) {
        // R2-F-11：删除带归属校验（服务层比对 createBy / 管理员）
        boolean result = reportDatasourceApplicationService.deleteDatasource(datasourceId, getCurrentUserId());
        return R.ok(result);
    }

    /**
     * 测试数据源连接
     */
    @PostMapping("/{datasourceId}/test")
    @Operation(summary = "测试数据源连接", description = "测试数据源连接是否正常")
    public R<ReportDatasourceResponseDTO> testConnection(
            @Parameter(description = "数据源ID") @PathVariable Long datasourceId) {
        // R2-F-11：测试连接带归属校验（服务层比对 createBy / 管理员）
        ReportDatasourceResponseDTO result = reportDatasourceApplicationService.testConnection(datasourceId, getCurrentUserId());
        return R.ok(result);
    }

    /**
     * 检查数据源名称是否存在
     */
    @GetMapping("/check/name")
    @Operation(summary = "检查数据源名称", description = "检查数据源名称是否已存在")
    public R<Boolean> checkDatasourceName(
            @Parameter(description = "数据源名称") @RequestParam String datasourceName,
            @Parameter(description = "排除的数据源ID") @RequestParam(required = false) Long excludeId) {
        boolean result = reportDatasourceApplicationService.existsByName(datasourceName, excludeId);
        return R.ok(result);
    }

    /**
     * 获取当前登录用户ID
     */
    private Long getCurrentUserId() {
        try {
            return Long.valueOf(StpUtil.getLoginId().toString());
        } catch (Exception e) {
            return 1L;
        }
    }
}