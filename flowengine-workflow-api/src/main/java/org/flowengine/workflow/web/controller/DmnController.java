package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.infrastructure.workflow.engine.DmnEngineService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Flowable DMN 决策表 REST API。
 * <p>路径前缀: /workflow/dmn
 */
@Slf4j
@Tag(name = "DMN 决策表管理", description = "Flowable DMN 决策表部署、查询与执行")
@RestController
@RequestMapping("/workflow/dmn")
@RequiredArgsConstructor
public class DmnController {

    private final DmnEngineService dmnEngineService;

    @Operation(summary = "获取 DMN 引擎信息（健康检查）")
    @GetMapping("/engine-info")
    public R engineInfo() {
        return R.ok(dmnEngineService.getEngineInfo());
    }

    @Operation(summary = "部署 DMN 决策表")
    @PostMapping("/deploy")
    public R deploy(@RequestBody DmnDeployDTO dto) {
        // 20261017-R2B(R2-052)：部署/删除/执行决策表属管理动作，flow:dmn:manage 未注册，内联管理员守卫
        assertDmnAdmin();
        try {
            Map<String, Object> result = dmnEngineService.deployDmn(dto.getDmnXml(), dto.getName());
            return R.ok("DMN 部署成功", result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (RuntimeException e) {
            log.error("DMN 部署失败: {}", e.getMessage(), e);
            return R.fail("DMN 部署失败: " + e.getMessage());
        }
    }

    @Operation(summary = "查询已部署决策列表（按 key 模糊匹配，keyLike 可空）")
    @GetMapping("/decisions")
    public R listDecisions(@RequestParam(required = false) String keyLike) {
        return R.ok(dmnEngineService.listDecisions(keyLike));
    }

    @Operation(summary = "按 key 获取最新版本决策")
    @GetMapping("/decisions/by-key/{key}")
    public R getDecisionByKey(@PathVariable String key) {
        Map<String, Object> table = dmnEngineService.getDecisionByKey(key);
        if (table == null) return R.fail("决策不存在: " + key);
        return R.ok(table);
    }

    @Operation(summary = "执行决策（按 key，期望单条规则命中，返回 Map）")
    @PostMapping("/execute")
    public R execute(@RequestBody DmnExecuteDTO dto) {
        // 20261017-R2B(R2-052)：触发规则计算属管理动作，内联管理员守卫
        assertDmnAdmin();
        try {
            Map<String, Object> result = dmnEngineService.executeDecisionWithSingleResult(dto.getDecisionKey(), dto.getVariables());
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (RuntimeException e) {
            log.error("DMN 执行失败: {}", e.getMessage(), e);
            return R.fail("DMN 执行失败: " + e.getMessage());
        }
    }

    @Operation(summary = "执行决策（按 key，返回 List，每条规则对应一个 Map）")
    @PostMapping("/execute-list")
    public R executeList(@RequestBody DmnExecuteDTO dto) {
        // 20261017-R2B(R2-052)：触发规则计算属管理动作，内联管理员守卫
        assertDmnAdmin();
        try {
            List<Map<String, Object>> result = dmnEngineService.executeDecision(dto.getDecisionKey(), dto.getVariables());
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (RuntimeException e) {
            log.error("DMN 执行失败: {}", e.getMessage(), e);
            return R.fail("DMN 执行失败: " + e.getMessage());
        }
    }

    @Operation(summary = "查询所有 DMN 部署")
    @GetMapping("/deployments")
    public R listDeployments() {
        return R.ok(dmnEngineService.listDeployments());
    }

    @Operation(summary = "删除 DMN 部署")
    @DeleteMapping("/deployments/{deploymentId}")
    public R deleteDeployment(@PathVariable String deploymentId) {
        // 20261017-R2B(R2-052)：删除决策表部署属管理动作，内联管理员守卫
        assertDmnAdmin();
        try {
            dmnEngineService.deleteDeployment(deploymentId);
            return R.ok("DMN 部署已删除", deploymentId);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (RuntimeException e) {
            log.error("DMN 删除失败: {}", e.getMessage(), e);
            return R.fail("DMN 删除失败: " + e.getMessage());
        }
    }

    private void assertDmnAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限管理 DMN 决策表，请联系管理员");
        }
    }

    public static class DmnDeployDTO {
        private String dmnXml;
        private String name;
        public String getDmnXml() { return dmnXml; }
        public void setDmnXml(String dmnXml) { this.dmnXml = dmnXml; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    public static class DmnExecuteDTO {
        private String decisionKey;
        private Map<String, Object> variables;
        public String getDecisionKey() { return decisionKey; }
        public void setDecisionKey(String decisionKey) { this.decisionKey = decisionKey; }
        public Map<String, Object> getVariables() { return variables; }
        public void setVariables(Map<String, Object> variables) { this.variables = variables; }
    }

    public static class DmnExecuteByIdDTO {
        @Deprecated
        private String decisionId;
        @Deprecated
        private Map<String, Object> variables;
        @Deprecated public String getDecisionId() { return decisionId; }
        @Deprecated public void setDecisionId(String decisionId) { this.decisionId = decisionId; }
        @Deprecated public Map<String, Object> getVariables() { return variables; }
        @Deprecated public void setVariables(Map<String, Object> variables) { this.variables = variables; }
    }
}
