package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.service.ProcessInfoApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程关联数据控制器。
 *
 * 兼容前端 /workflow/related/* 调用口径，避免接口存在但后端无承接造成隐性断点。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/related")
@Tag(name = "流程关联数据", description = "流程实例关联数据读写")
@SaCheckLogin
public class WorkflowRelatedDataController {

    private final ProcessInfoApplicationService processInfoApplicationService;

    @GetMapping("/list")
    @Operation(summary = "获取关联数据")
    public R<List<Map<String, Object>>> list(
            @Parameter(description = "实例ID") @RequestParam(name = "instanceId") String instanceId,
            @Parameter(description = "步骤ID") @RequestParam(name = "stepId", required = false) String stepId) {
        log.info("获取关联数据: instanceId={}, stepId={}", instanceId, stepId);
        return R.ok(processInfoApplicationService.getRelatedDataList(instanceId, stepId));
    }

    @PostMapping("/add")
    @Operation(summary = "保存关联数据")
    public R<Void> add(@RequestBody Map<String, Object> body) {
        String instanceId = body.get("instanceId") == null ? null : String.valueOf(body.get("instanceId"));
        String stepId = body.get("stepId") == null ? null : String.valueOf(body.get("stepId"));

        // 兼容旧新调用：允许 dataList/data 双字段作为载荷，统一归一为列表后再保存。
        Object rawList = body.get("dataList") != null ? body.get("dataList") : body.get("data");
        List<Map<String, Object>> dataList = normalizeDataList(rawList);

        log.info("保存关联数据: instanceId={}, stepId={}, count={}", instanceId, stepId, dataList.size());
        processInfoApplicationService.saveRelatedData(instanceId, stepId, dataList);
        return R.ok("success");
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除关联数据")
    public R<Void> delete(
            @Parameter(description = "实例ID或instId:stepId") @RequestParam String id) {
        log.info("删除关联数据: id={}", id);
        processInfoApplicationService.deleteRelatedData(id);
        return R.ok("success");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> normalizeDataList(Object rawList) {
        if (rawList instanceof List<?> list) {
            return list.stream()
                    .filter(item -> item instanceof Map<?, ?>)
                    .map(item -> (Map<String, Object>) item)
                    .toList();
        }
        return List.of();
    }
}
