package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.step.dto.OaVStepDTO;
import org.flowengine.workflow.application.step.dto.OaVStepSaveRequest;
import org.flowengine.workflow.application.step.service.OaVStepApplicationService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * OA虚拟步骤控制器
 * <p>提供OA虚拟步骤的完整CRUD接口
 *
 * API前缀: /workflow/oa-vstep
 *
 * 功能:
 * - 查询虚拟步骤列表
 * - 查询单个虚拟步骤
 * - 保存/更新虚拟步骤
 * - 删除虚拟步骤
 * - 批量保存虚拟步骤
 * - 复制虚拟步骤
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/oa-vstep")
@Tag(name = "OA虚拟步骤管理", description = "OA虚拟步骤的CRUD操作接口")
public class OaVStepController {

    private final OaVStepApplicationService oaVStepApplicationService;

    /**
     * 查询模型下的虚拟步骤列表
     */
    @GetMapping("/list")
    @Operation(summary = "查询虚拟步骤列表", description = "根据模型ID查询所有虚拟步骤")
    @SaCheckPermission("workflow:vstep:list")
    public R<List<OaVStepDTO>> list(
            @Parameter(description = "模型ID") @RequestParam String modelid) {
        log.info("查询虚拟步骤列表: modelid={}", modelid);
        List<OaVStepDTO> list = oaVStepApplicationService.getByModelId(modelid);
        return R.ok(list);
    }

    /**
     * 查询单个虚拟步骤
     */
    @GetMapping
    @Operation(summary = "查询虚拟步骤详情", description = "根据ID查询虚拟步骤详情")
    @SaCheckPermission("workflow:vstep:query")
    public R<OaVStepDTO> get(
            @Parameter(description = "主键ID") @RequestParam Long id) {
        log.info("查询虚拟步骤详情: id={}", id);
        OaVStepDTO dto = oaVStepApplicationService.getById(id);
        return R.ok(dto);
    }

    /**
     * 保存虚拟步骤
     */
    @PostMapping
    @Operation(summary = "保存虚拟步骤", description = "新增或更新虚拟步骤")
    @SaCheckPermission("workflow:vstep:add")
    public R<Long> save(@RequestBody OaVStepSaveRequest request) {
        log.info("保存虚拟步骤: modelid={}, stepid={}", request.getModelid(), request.getStepid());
        Long id = oaVStepApplicationService.save(request);
        if (id != null) {
            return R.ok(id);
        }
        return R.fail("保存失败");
    }

    /**
     * 更新虚拟步骤
     */
    @PutMapping
    @Operation(summary = "更新虚拟步骤", description = "更新虚拟步骤信息")
    @SaCheckPermission("workflow:vstep:edit")
    public R<Void> update(@RequestBody OaVStepSaveRequest request) {
        log.info("更新虚拟步骤: id={}", request.getId());
        boolean success = oaVStepApplicationService.update(request);
        return success ? R.ok() : R.fail("更新失败");
    }

    /**
     * 删除虚拟步骤
     */
    @DeleteMapping
    @Operation(summary = "删除虚拟步骤", description = "根据ID删除虚拟步骤（软删除）")
    @SaCheckPermission("workflow:vstep:remove")
    public R<Void> delete(
            @Parameter(description = "主键ID") @RequestParam Long id) {
        log.info("删除虚拟步骤: id={}", id);
        boolean success = oaVStepApplicationService.delete(id);
        return success ? R.ok() : R.fail("删除失败");
    }

    /**
     * 根据虚拟步骤ID删除
     */
    @DeleteMapping("/by-vstepid")
    @Operation(summary = "根据VStepId删除", description = "根据虚拟步骤ID删除虚拟步骤")
    @SaCheckPermission("workflow:vstep:remove")
    public R<Void> deleteByVStepId(
            @Parameter(description = "虚拟步骤ID") @RequestParam Integer vstepid) {
        log.info("根据VStepId删除: vstepid={}", vstepid);
        boolean success = oaVStepApplicationService.deleteByVStepId(vstepid);
        return success ? R.ok() : R.fail("删除失败");
    }

    /**
     * 批量保存虚拟步骤
     */
    @PostMapping("/batch")
    @Operation(summary = "批量保存虚拟步骤", description = "批量保存多个虚拟步骤")
    @SaCheckPermission("workflow:vstep:add")
    public R<Integer> batchSave(
            @Parameter(description = "模型ID") @RequestParam String modelid,
            @Parameter(description = "步骤ID") @RequestParam String stepid,
            @RequestBody List<OaVStepSaveRequest> vsteps) {
        log.info("批量保存虚拟步骤: modelid={}, stepid={}, count={}", modelid, stepid, vsteps.size());
        int count = oaVStepApplicationService.batchSave(modelid, stepid, vsteps);
        return R.ok(count);
    }

    /**
     * 复制虚拟步骤到新步骤
     */
    @PostMapping("/copy")
    @Operation(summary = "复制虚拟步骤", description = "将源步骤的虚拟步骤复制到目标步骤")
    @SaCheckPermission("workflow:vstep:add")
    public R<Integer> copyToStep(
            @Parameter(description = "源步骤ID") @RequestParam String sourceStepid,
            @Parameter(description = "目标步骤ID") @RequestParam String targetStepid,
            @Parameter(description = "目标模型ID") @RequestParam String targetModelid) {
        log.info("复制虚拟步骤: sourceStepid={}, targetStepid={}, targetModelid={}",
                sourceStepid, targetStepid, targetModelid);
        int count = oaVStepApplicationService.copyToStep(sourceStepid, targetStepid, targetModelid);
        return R.ok(count);
    }
}
