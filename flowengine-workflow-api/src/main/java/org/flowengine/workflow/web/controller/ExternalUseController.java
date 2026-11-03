package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ExternalApplyDTO;
import org.flowengine.workflow.application.workflow.dto.ExternalStartDTO;
import org.flowengine.workflow.application.workflow.service.ExternalUseService;
import org.flowengine.workflow.application.workflow.vo.ExternalConfigVO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ExternalConfigPO;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/external", "/workflow/workflow/external"})
@Tag(name = "外部系统使用", description = "外部系统启动流程相关接口")
public class ExternalUseController {

    private final ExternalUseService externalUseService;

    @PostMapping("/start")
    @Operation(summary = "启动流程", description = "外部系统启动流程实例")
    public R<Map<String, Object>> startProcess(
            @RequestHeader(value = "apiKey", required = false) String apiKeyHeader,
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "启动人登录名") @RequestParam(required = false) String loginName,
            @Parameter(description = "APIKey") @RequestParam(required = false) String apiKey,
            @Parameter(description = "时间戳") @RequestParam(required = false) String timestamp,
            @Parameter(description = "随机串") @RequestParam(required = false) String nonce,
            @Parameter(description = "签名") @RequestParam(required = false) String signature) {
        log.info("外部系统启动流程请求: procId={}, loginName={}", procId, loginName);
        ExternalStartDTO dto = new ExternalStartDTO();
        dto.setProcId(procId);
        dto.setLoginName(loginName);
        String resolvedApiKey = apiKey != null && !apiKey.isBlank() ? apiKey : apiKeyHeader;
        dto.setApiKey(resolvedApiKey);
        try {
            externalUseService.validateSignedRequest(resolvedApiKey, timestamp, nonce, signature);
            Map<String, Object> result = externalUseService.startProcess(dto);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("外部启动流程失败: procId={}", procId, e);
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/apply")
    @Operation(summary = "获取申请步骤", description = "获取外部使用的流程申请步骤信息")
    public R<ExternalApplyDTO> getApplyStep(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("获取外部申请步骤请求: procId={}", procId);
        return R.ok(externalUseService.getApplyStep(procId));
    }

    @PostMapping("/submit")
    @Operation(summary = "提交表单", description = "外部系统提交表单数据")
    public R<Map<String, Object>> submitForm(@Validated @RequestBody ExternalStartDTO dto) {
        log.info("外部提交表单请求: procId={}", dto.getProcId());
        try {
            Map<String, Object> result = externalUseService.submitForm(dto);
            return R.ok(result);
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 20261102-匿名发起（外部使用开关驱动）====================
    // 下面两个端点是「流程定义 → 外部使用=是」后，前端在开关下方展示给访客的新建流程地址
    // 真正要访问的后端接口：未登录即可打开申请页、未登录即可提交发起。
    //
    // 免登录的实现方式与理由：
    //   全局 Sa-Token 拦截器在 SecurityConfig#addInterceptors 里注册为
    //   new SaInterceptor(authFunction) + addPathPatterns("/**")，authFunction 会对
    //   AllUrlHandler 收集到的**全部**映射路径执行 StpUtil.checkLogin()，
    //   它并不认识 @SaIgnore。真正让它短路的是 sa-token 自身的注解链路：
    //     SaInterceptor.preHandle 先做注解校验（isAnnotation 默认 true）
    //     → @SaIgnore 命中 SaIgnoreHandler → SaRouter.stop() 抛 StopMatchException
    //     → preHandle 的 try/catch 捕获后直接 return true，authFunction 根本不执行。
    //   （已用 javap 核对 1.45.0 字节码：preHandle 的异常表覆盖 0~46，注解校验与
    //    authFunction.run 同在 try 块内，@SaIgnore 抛出的 StopMatchException 能短路后者。）
    //   因此按 application.yml security.excludes 注释（F-01 整改）要求的做法：
    //   **逐方法标注 @SaIgnore，不往 excludes 加前缀**——加前缀会让整条拦截器不执行，
    //   连本类的 assertExternalConfigAdmin 与其它 /workflow/** 接口的登录校验一起失效。
    //
    // 准入条件（deny-by-default，全部在服务层校验，控制器不重复实现）：
    //   1) 流程必须存在（procId 兼容 Flowable procdef id 与 fe_wf_model.id/model_key）；
    //   2) 该模型的 fe_wf_model.external_use 必须为 1，否则报「该流程未开启外部使用」；
    //   3) 匿名通道丢弃调用方传入的 variables / loginName / businessKey，
    //      只接受固定两键（applicantName、applicantPhone），杜绝外部访客注入流程变量
    //      操纵网关分支与审批人解析；发起人固定为 guest。

    @SaIgnore
    @GetMapping("/anon/apply")
    @Operation(summary = "获取申请步骤（免登录）", description = "外部使用开启后，访客打开新建流程页时读取申请步骤信息")
    public R<ExternalApplyDTO> anonApplyStep(
            @Parameter(description = "流程ID（procId 或模型ID）") @RequestParam String procId) {
        log.info("获取匿名申请步骤: procId={}", procId);
        try {
            return R.ok(externalUseService.getAnonApplyStep(procId));
        } catch (Exception e) {
            // 免登录端点不抛 500：流程不存在/未开启外部使用等一律以业务失败返回，
            // 前端据此渲染「链接无效」提示，也避免异常栈里带上内部实现细节。
            log.warn("获取匿名申请步骤失败: procId={}, msg={}", procId, e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    @SaIgnore
    @PostMapping("/anon/start")
    @Operation(summary = "匿名发起流程（免登录）", description = "外部使用开启后，访客无需登录提交新建流程")
    public R<Map<String, Object>> anonStart(@RequestBody ExternalStartDTO dto) {
        log.info("匿名发起流程: procId={}", dto == null ? null : dto.getProcId());
        try {
            return R.ok(externalUseService.startProcessAnonymous(dto));
        } catch (Exception e) {
            log.warn("匿名发起流程失败: procId={}, msg={}",
                    dto == null ? null : dto.getProcId(), e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/config")
    @Operation(summary = "获取外部配置", description = "获取外部系统配置信息")
    public R<ExternalConfigVO> getConfig(
            @Parameter(description = "外部系统标识") @RequestParam String system) {
        log.info("获取外部系统配置: system={}", system);
        return R.ok(externalUseService.getConfig(system));
    }

    @PostMapping("/config")
    @Operation(summary = "保存外部配置", description = "保存外部系统配置")
    public R<String> saveConfig(@Validated @RequestBody ExternalConfigPO config) {
        // 20261017-R2B(R2-040)：外部接入方配置管理属管理动作，无已注册权限点，内联管理员守卫
        assertExternalConfigAdmin();
        log.info("保存外部系统配置: system={}", config.getExternalSystem());
        externalUseService.saveConfig(config);
        return new R<>(R.SUCCESS_CODE, "保存成功", null);
    }

    @DeleteMapping("/config/{configId}")
    @Operation(summary = "删除外部配置", description = "删除外部系统配置")
    public R<String> deleteConfig(
            @Parameter(description = "配置ID") @PathVariable String configId) {
        assertExternalConfigAdmin();
        log.info("删除外部系统配置: configId={}", configId);
        externalUseService.deleteConfig(configId);
        return new R<>(R.SUCCESS_CODE, "删除成功", null);
    }

    @GetMapping("/query")
    @Operation(summary = "查询流程实例", description = "外部系统查询流程实例信息")
    public R<Map<String, Object>> queryInst(
            @Parameter(description = "APIKey") @RequestParam String apiKey,
            @Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("外部查询流程实例: instId={}", instId);
        return R.ok(externalUseService.queryInst(apiKey, instId));
    }

    @GetMapping("/query-list")
    @Operation(summary = "查询流程实例列表", description = "外部系统查询流程实例列表")
    public R<List<Map<String, Object>>> queryInstList(
            @Parameter(description = "APIKey") @RequestParam String apiKey,
            @Parameter(description = "流程ID") @RequestParam(required = false) String procId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") int size) {
        log.info("外部查询流程实例列表: procId={}", procId);
        return R.ok(externalUseService.queryInstList(apiKey, procId, page, size));
    }

    @GetMapping("/link")
    @Operation(summary = "生成外部流程链接(兼容)")
    public R<Map<String, Object>> externalLink(@RequestParam String procId,
                                               @RequestParam(required = false) String loginName) {
        return R.ok(externalUseService.generateExternalLink(procId, loginName));
    }

    @PostMapping("/enable")
    @Operation(summary = "启用外部流程(兼容)")
    public R<Void> enableExternal(@RequestParam(required = false) String configId,
                                  @RequestParam(required = false) String id) {
        assertExternalConfigAdmin();
        String resolvedId = configId != null && !configId.isBlank() ? configId : id;
        try {
            externalUseService.updateExternalEnabled(resolvedId, true);
            return R.ok();
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/disable")
    @Operation(summary = "停用外部流程(兼容)")
    public R<Void> disableExternal(@RequestParam(required = false) String configId,
                                   @RequestParam(required = false) String id) {
        assertExternalConfigAdmin();
        String resolvedId = configId != null && !configId.isBlank() ? configId : id;
        try {
            externalUseService.updateExternalEnabled(resolvedId, false);
            return R.ok();
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 20261017-R2B(R2-040)：外部接入方配置（保存/删除/启用/停用）属管理动作。
     * 模块内无已注册的 external:config:manage 权限点（新增需数据库菜单配置，否则全员 403），
     * 按 fix-spec 权限点决策规则③内联管理员守卫。
     */
    private void assertExternalConfigAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new WorkflowBusinessException(403, "无权限管理外部接入配置，请联系管理员");
        }
    }
}

