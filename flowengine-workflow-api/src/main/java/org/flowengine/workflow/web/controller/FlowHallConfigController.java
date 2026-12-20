package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workflow.application.definition.FlowHallConfigApplicationService;
import org.flowengine.workflow.application.definition.dto.FlowHallConfigDTO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程「使用帮助（办事指南）」配置接口。
 *
 * 依赖：FlowHallConfigApplicationService
 * 被依赖：前端 views/_business/workflow/workflow/hall-config（配置页与预览页）
 * 约束：只做「收参 → 转发 → 组装返回」，不写任何判断与转换
 *
 *
 * 刻意不加 @SaCheckPermission：本页面是 elegant-router 静态路由，sys_menu 里没有对应记录，
 * 权限字符无处挂载；此时新加一个从未授予任何角色的权限，等于让所有现在能配置的用户全部 403，
 * 比原来「配置存本地、人人可配」还倒退。这里只依赖全局拦截器的登录校验，
 * 等页面接入动态菜单后再补 workflow:hall:list / workflow:hall:edit。
 */
@Slf4j
@RestController
@RequestMapping("/workflow/definition/hall/config")
@RequiredArgsConstructor
@Tag(name = "流程使用帮助配置", description = "办事指南页面的整体读写")
@SaCheckLogin
public class FlowHallConfigController {

    private final FlowHallConfigApplicationService flowHallConfigApplicationService;

    /**
     * 读取用户配置。
     *
     * data 为 null 表示该流程还没有配置过，前端据此回落到默认数据。
     */
    @Operation(summary = "查询流程使用帮助配置")
    @GetMapping("/{definitionId}")
    public R<FlowHallConfigDTO> getHallConfig(
            @Parameter(description = "流程定义ID") @PathVariable String definitionId) {
        return R.ok(flowHallConfigApplicationService.getByDefinitionId(definitionId));
    }

    /**
     * 保存（覆盖）整个配置。
     *
     * 路径不写 "/"：Spring 6 起默认关闭 trailing-slash 匹配，
     * {@code @PostMapping("/")} 只会匹配 …/hall/config/，前端按常规不带斜杠提交会 404。
     */
    @Operation(summary = "保存流程使用帮助配置")
    @PostMapping
    public R<Void> saveHallConfig(@RequestBody FlowHallConfigDTO dto) {
        flowHallConfigApplicationService.save(dto, LoginHelper.getUserIdStr());
        return R.ok("success");
    }

    /**
     * 删除用户配置，页面回到默认数据。
     */
    @Operation(summary = "重置流程使用帮助配置")
    @DeleteMapping("/{definitionId}")
    public R<Void> deleteHallConfig(
            @Parameter(description = "流程定义ID") @PathVariable String definitionId) {
        flowHallConfigApplicationService.deleteByDefinitionId(definitionId);
        return R.ok("success");
    }
}
