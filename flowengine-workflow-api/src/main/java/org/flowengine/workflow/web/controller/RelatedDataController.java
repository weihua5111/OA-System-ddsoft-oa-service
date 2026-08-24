package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.RelatedDataApplicationService;
import org.flowengine.workflow.application.workflow.vo.RelatedDataVO;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 关联数据控制器- 基于DDD架构的关联数据CRUD
 *
 * API前缀: /workflow/related/v2
 * 提供完整的关联数据管理功能
 *
 * 功能:
 * - 关联数据列表查询
 * - 关联数据详情
 * - 关联数据创建
 * - 关联数据更新
 * - 关联数据删除
 * - 按类型查询
 * - 批量操作
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/related/v2")
@Tag(name = "关联数据管理v2", description = "基于DDD架构的关联数据管理接口")
public class RelatedDataController {

    private final RelatedDataApplicationService relatedDataApplicationService;

    /**
     * 获取流程实例的关联数据列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取关联数据列表", description = "获取流程实例的关联数据列表")
    @SaCheckPermission("workflow:related:query")
    public R<List<RelatedDataVO>> list(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "数据类型") @RequestParam(required = false) String dataType) {

        List<RelatedDataVO> result;
        if (stepId != null && !stepId.isEmpty()) {
            result = relatedDataApplicationService.getByInstIdAndStepId(instId, stepId);
        } else if (dataType != null && !dataType.isEmpty()) {
            result = relatedDataApplicationService.getByDataType(instId, dataType);
        } else {
            result = relatedDataApplicationService.getByInstId(instId);
        }

        return R.ok(result);
    }

    /**
     * 获取关联数据详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取关联数据详情", description = "根据ID获取关联数据详情")
    @SaCheckPermission("workflow:related:query")
    public R<RelatedDataVO> detail(
            @Parameter(description = "数据ID") @PathVariable Long id) {
        log.info("获取关联数据详情: id={}", id);
        RelatedDataVO data = relatedDataApplicationService.getById(id);
        if (data == null) {
            return R.fail("关联数据不存在");
        }
        return R.ok(data);
    }

    /**
     * 创建关联数据
     */
    @PostMapping
    @Operation(summary = "创建关联数据", description = "创建新的关联数据")
    @SaCheckPermission("workflow:related:edit")
    public R<Long> create(@RequestBody RelatedDataCreateRequest request) {
        log.info("创建关联数据: instId={}, dataType={}, dataKey={}",
                request.getInstId(), request.getDataType(), request.getDataKey());

        // 校验数据键是否存在
        if (relatedDataApplicationService.checkDataKeyExists(
                request.getInstId(), request.getStepId(), request.getDataKey())) {
            return R.fail("数据键已存在");
        }

        Long id = relatedDataApplicationService.create(
                RelatedDataApplicationService.RelatedDataCreateRequest.builder()
                        .instId(request.getInstId())
                        .stepId(request.getStepId())
                        .dataType(request.getDataType())
                        .dataKey(request.getDataKey())
                        .dataValue(request.getDataValue())
                        .createUser(request.getCreateUser())
                        .build()
        );

        return R.ok(id);
    }

    /**
     * 更新关联数据
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新关联数据", description = "更新关联数据信息")
    @SaCheckPermission("workflow:related:edit")
    public R<Void> update(
            @Parameter(description = "数据ID") @PathVariable Long id,
            @RequestBody RelatedDataUpdateRequest request) {
        log.info("更新关联数据: id={}", id);

        try {
            relatedDataApplicationService.update(id,
                    RelatedDataApplicationService.RelatedDataUpdateRequest.builder()
                            .dataType(request.getDataType())
                            .dataKey(request.getDataKey())
                            .dataValue(request.getDataValue())
                            .build()
            );
            return R.ok();
        } catch (RuntimeException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 删除关联数据
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除关联数据", description = "删除指定的关联数据")
    @SaCheckPermission("workflow:related:edit")
    public R<Void> delete(
            @Parameter(description = "数据ID") @PathVariable Long id) {
        log.info("删除关联数据: id={}", id);

        try {
            relatedDataApplicationService.delete(id);
            return R.ok();
        } catch (RuntimeException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 批量创建关联数据
     */
    @PostMapping("/batch")
    @Operation(summary = "批量创建关联数据", description = "批量创建关联数据")
    @SaCheckPermission("workflow:related:edit")
    public R<Integer> batchCreate(@RequestBody List<RelatedDataCreateRequest> requests) {
        log.info("批量创建关联数据: count={}", requests.size());

        int count = relatedDataApplicationService.batchCreate(
                requests.stream()
                        .map(r -> RelatedDataApplicationService.RelatedDataCreateRequest.builder()
                                .instId(r.getInstId())
                                .stepId(r.getStepId())
                                .dataType(r.getDataType())
                                .dataKey(r.getDataKey())
                                .dataValue(r.getDataValue())
                                .createUser(r.getCreateUser())
                                .build())
                        .toList()
        );

        return R.ok(count);
    }

    /**
     * 批量删除关联数据
     */
    @PostMapping("/batch-delete")
    @Operation(summary = "批量删除关联数据", description = "批量删除关联数据")
    @SaCheckPermission("workflow:related:edit")
    public R<Integer> batchDelete(@RequestBody BatchDeleteRequest request) {
        log.info("批量删除关联数据: ids={}", request.getIds());

        int count = relatedDataApplicationService.batchDelete(request.getIds());
        return R.ok(count);
    }

    /**
     * 删除流程实例的所有关联数据
     */
    @DeleteMapping("/inst/{instId}")
    @Operation(summary = "删除实例所有关联数据", description = "删除流程实例的所有关联数据")
    @SaCheckPermission("workflow:related:edit")
    public R<Void> deleteByInstId(
            @Parameter(description = "实例ID") @PathVariable String instId) {
        log.info("删除流程实例的所有关联数据: instId={}", instId);

        relatedDataApplicationService.deleteByInstId(instId);
        return R.ok();
    }

    // ==================== 请求DTO ====================

    @lombok.Data
    public static class RelatedDataCreateRequest {
        private String instId;
        private String stepId;
        private String dataType;
        private String dataKey;
        private String dataValue;
        private Long createUser;
    }

    @lombok.Data
    public static class RelatedDataUpdateRequest {
        private String dataType;
        private String dataKey;
        private String dataValue;
    }

    @lombok.Data
    public static class BatchDeleteRequest {
        private List<Long> ids;
    }
}
