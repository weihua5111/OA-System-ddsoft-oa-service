package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessSettingCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessSettingQueryDTO;
import org.flowengine.workflow.application.workflow.service.ProcessSettingApplicationService;
import org.flowengine.workflow.application.workflow.vo.ProcSettingVO;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程设置控制器
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/setting")
@Tag(name = "流程设置管理", description = "流程设置相关接口")
public class ProcessSettingController {

    private final ProcessSettingApplicationService processSettingApplicationService;

    @PostMapping("/create")
    @Operation(summary = "创建设置", description = "创建设置")
    public R<Long> create(@Validated @RequestBody ProcessSettingCreateDTO dto) {
        // 20261017-R2B(R2-055)：流程设置写操作属管理动作，flow:setting:edit 未注册，内联管理员守卫
        assertSettingAdmin();
        String userId = getCurrentUserId();
        log.info("创建设置请求: procDefKey={}, settingType={}, userId={}",
                dto.getProcDefKey(), dto.getSettingType(), userId);
        return R.ok(processSettingApplicationService.create(dto, userId));
    }

    @PutMapping("/update/{id}")
    @Operation(summary = "更新设置", description = "更新设置")
    public R<Void> update(@PathVariable Long id,
                          @Validated @RequestBody ProcessSettingCreateDTO dto) {
        // 20261017-R2B(R2-055)：更新设置属管理动作，内联管理员守卫
        assertSettingAdmin();
        String userId = getCurrentUserId();
        log.info("更新设置请求: id={}, userId={}", id, userId);
        processSettingApplicationService.update(id, dto, userId);
        return R.ok();
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取设置详情", description = "根据ID获取设置详情")
    public R<ProcSettingVO> getById(@PathVariable Long id) {
        return R.ok(processSettingApplicationService.getById(id));
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询流程设置列表", description = "分页查询流程设置列表")
    public R<List<ProcSettingVO>> queryPage(@Validated ProcessSettingQueryDTO query) {
        return R.ok(processSettingApplicationService.queryPage(query));
    }

    @GetMapping("/procDef/{procDefKey}")
    @Operation(summary = "根据流程查询所有设置", description = "根据流程定义Key查询所有设置")
    public R<List<ProcSettingVO>> getByProcDefKey(@PathVariable String procDefKey) {
        return R.ok(processSettingApplicationService.getByProcDefKey(procDefKey));
    }

    @GetMapping("/procDef/{procDefKey}/type/{settingType}")
    @Operation(summary = "根据流程定义Key和类型查询设置", description = "根据流程定义Key和类型查询设置")
    public R<List<ProcSettingVO>> getByProcDefKeyAndType(
            @PathVariable String procDefKey, @PathVariable String settingType) {
        return R.ok(processSettingApplicationService.getByProcDefKeyAndType(procDefKey, settingType));
    }

    @PutMapping("/{id}/toggle")
    @Operation(summary = "切换状态", description = "启用/禁用流程设置")
    public R<Void> toggleStatus(@PathVariable Long id,
                                  @RequestParam Integer status) {
        // 20261017-R2B(R2-055)：启停设置属管理动作，内联管理员守卫
        assertSettingAdmin();
        String userId = getCurrentUserId();
        log.info("切换设置状态: id={}, status={}, userId={}", id, status, userId);
        processSettingApplicationService.toggleStatus(id, status, userId);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除设置", description = "删除设置")
    public R<Void> delete(@PathVariable Long id) {
        // 20261017-R2B(R2-055)：删除设置属管理动作，内联管理员守卫
        assertSettingAdmin();
        String userId = getCurrentUserId();
        log.info("删除设置请求: id={}, userId={}", id, userId);
        processSettingApplicationService.delete(id, userId);
        return R.ok();
    }

    /**
     * 20261015-chenweihua：取 SaToken 当前登录用户 ID；登录态异常时返回 null。
     * 为什么：原实现从 X-User-Id 请求头取操作人，该头由前端全局注入且客户端完全可控，
     * 可冒用他人身份创建设置、切换启停与删除，也让设置表的操作人字段失真。
     */
    private String getCurrentUserId() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 20261017-R2B(R2-055)：流程设置写操作，flow:setting:edit 未注册，内联管理员守卫。
     */
    private void assertSettingAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限管理流程设置，请联系管理员");
        }
    }
}
