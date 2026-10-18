package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.model.FlowModelApplicationService;
import org.flowengine.workflow.application.workflow.dto.ProcessDefinitionDTO;
import org.flowengine.workflow.application.workflow.service.ProcessDefinitionApplicationService;
import org.flowengine.workflow.application.workflow.vo.ProcessDefinitionVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.web.controller.util.ModelIdResolver;
import org.flowable.engine.RepositoryService;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
@Slf4j
@RequestMapping({"/workflow/definition", "/workflow/workflow/business-diagram", "/workflow/workflow/highlight", "/workflow/workflow/process-app", "/workflow/workflow/process-app/home"})
@Tag(name = "流程定义管理", description = "流程定义相关接口")
public class ProcessDefinitionController {

    private final ProcessDefinitionApplicationService processDefinitionApplicationService;
    private final FlowModelApplicationService flowModelApplicationService;
    private final FlowableEngineService flowableEngineService;
    private final RepositoryService processDefinitionRepositoryService;
    private final ModelIdResolver modelIdResolver;

    @GetMapping("/list")
    @Operation(summary = "获取流程定义列表", description = "兼容前端分页/非分页查询")
    public R<?> getDefinitionList(
            @Parameter(description = "分类ID(旧口径)") @RequestParam(required = false) Long cateid,
            @Parameter(description = "分类ID(新口径)") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "页码") @RequestParam(required = false) Integer pageNum,
            @Parameter(description = "每页条数") @RequestParam(required = false) Integer pageSize,
            @Parameter(description = "kind: query(默认)/recent(最近更新)/favorite(收藏)") @RequestParam(required = false) String kind) {

        Long category = categoryId != null ? categoryId : cateid;

        // 取当前登录用户信息用于权限过滤；管理员直接放行所有
        Long currentUserId = SecurityUtils.getUserId();
        Long currentDeptId = SecurityUtils.getDeptId();
        boolean isAdmin = SecurityUtils.isAdmin();

        // 有分页参数时走分页口径；无分页参数时走旧口径（全量返回）
        boolean needsPagination = pageNum != null || pageSize != null || keyword != null;
        if (needsPagination) {
            int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
            int size = pageSize == null || pageSize < 1 ? 10 : pageSize;
            PageResult<ProcessDefinitionDTO> result = processDefinitionApplicationService
                    .list(keyword, category, kind, page, size, currentUserId, currentDeptId, isAdmin);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("list", result.getList());
            payload.put("total", result.getTotal());
            payload.put("pageNum", page);
            payload.put("pageSize", size);
            return R.ok(payload);
        }

        // 旧口径保持不变
        List<ProcessDefinitionVO> list = processDefinitionApplicationService.getDefinitionList(category);
        return R.ok(list);
    }

    /**
     * 20260801-bug-fix：草稿/未发布流程定义单源列表（只读 fe_wf_model）。
     *
     * <p>与 {@link #getDefinitionList} 走双源不同，本接口只查草稿/未发布的 model，
     * 用于发起页/列表页把"草稿"和"已发布"分开展示。前端按 status 字段区分。
     */
    @GetMapping("/drafts")
    @Operation(summary = "草稿流程定义列表", description = "只读 fe_wf_model，返回未发布的草稿/未发布 model")
    public R<?> getDefinitionDrafts(
            @Parameter(description = "关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "分类ID") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "页码") @RequestParam(required = false) Integer pageNum,
            @Parameter(description = "每页条数") @RequestParam(required = false) Integer pageSize) {

        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 10 : pageSize;
        PageResult<ProcessDefinitionDTO> result = processDefinitionApplicationService
                .listDrafts(keyword, categoryId, page, size);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("list", result.getList());
        payload.put("total", result.getTotal());
        payload.put("pageNum", page);
        payload.put("pageSize", size);
        return R.ok(payload);
    }

    /**
     * 20260801-bug-fix：已部署流程定义列表（单源 Flowable）。
     *
     * <p>用于发起页"可发起流程"、应用中心"已发布"标签。
     * <p>与 {@link #getDefinitionDrafts} 对偶：一个只读 Flowable（act_re_procdef），一个只读 fe_wf_model。
     */
    @GetMapping("/published")
    @Operation(summary = "已部署流程定义列表", description = "只读 Flowable.act_re_procdef")
    public R<?> getDefinitionPublished(
            @Parameter(description = "关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "分类ID") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "页码") @RequestParam(required = false) Integer pageNum,
            @Parameter(description = "每页条数") @RequestParam(required = false) Integer pageSize) {

        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 10 : pageSize;
        PageResult<ProcessDefinitionDTO> result = processDefinitionApplicationService
                .listPublished(keyword, categoryId, page, size);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("list", result.getList());
        payload.put("total", result.getTotal());
        payload.put("pageNum", page);
        payload.put("pageSize", size);
        return R.ok(payload);
    }

    /**
     * 20260801-bug-fix：使用正则约束 procId 排除字面量路由（drafts/published/list/xml/image/process/all/count/apps/statistics/dashboard/key）。
     * <p>原因：Spring MVC 在某些版本下对类级别多前缀 {@code @RequestMapping({...})} 的字面量路由排序异常，
     * 可能导致 {@code /workflow/definition/drafts} 被 {@code /{procId}} 抢先匹配抛出"流程定义不存在: drafts"。
     * <p>这个正则约束保证 procId 必须匹配真实 ID 格式（数字 ID / 字母数字 key），永远不匹配字面量。
     * <p>字符集：{@code [a-zA-Z0-9_:-]} — 覆盖 fe_wf_proc_info.id（数字 Long 字符串）、fe_wf_model.model_key（字母数字下划线）、Flowable procDefId（key:version:deployId 含冒号）。
     */
    @GetMapping("/{procId:[a-zA-Z0-9_:\\-]+}")
    @Operation(summary = "获取流程定义详情", description = "根据流程定义ID获取详情")
    public R<ProcessDefinitionVO> getDefinition(
            @Parameter(description = "流程定义ID") @PathVariable String procId) {
        ProcessDefinitionVO procInfo = processDefinitionApplicationService.getDefinition(procId);
        return R.ok(procInfo);
    }

    @GetMapping("/{id:[a-zA-Z0-9_:\\-]+}/xml")
    @Operation(summary = "获取流程定义XML")
    public R<String> getDefinitionXml(@PathVariable String id) {
        return R.ok("success", processDefinitionApplicationService.getDefinitionXml(id));
    }

    /**
     * 20260801-bug-fix：取 Flowable 真实已部署的最新版本号
     *
     * <p>背景：fe_wf_model.proc_version / fe_wf_proc_info.version 与 Flowable 的 version_
     * 因为历史部署链路（FlowableModelEditorService.publishModel）不维护业务表，可能落后。
     * 该接口直查 Flowable.latestVersion()，作为单一可信源给前端编辑器、流程定义页用。
     */
    @GetMapping("/key/{key}/latest-deploy-version")
    @Operation(summary = "取 Flowable 真实已部署最新版本号")
    public R<Map<String, Object>> getLatestDeployedVersion(
            @Parameter(description = "流程 modelKey") @PathVariable String key) {
        return R.ok(processDefinitionApplicationService.getLatestDeployedVersion(key));
    }

    @GetMapping("/{id:[a-zA-Z0-9_:\\-]+}/image")
    @Operation(summary = "获取流程定义图")
    public R<String> getDefinitionImage(@PathVariable String id) {
        return R.ok("success", processDefinitionApplicationService.getDefinitionSvg(id));
    }

    @GetMapping("/image")
    @Operation(summary = "获取业务流程图(兼容)")
    public R<String> getBusinessDiagramImage(
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String procId,
            @RequestParam(required = false) String instId) {
        String id = definitionId != null && !definitionId.isBlank() ? definitionId : procId;
        if (id == null || id.isBlank()) {
            id = instId;
        }
        if (id == null || id.isBlank()) {
            return R.fail("流程定义ID为空");
        }
        return R.ok("success", processDefinitionApplicationService.getDefinitionSvg(id));
    }

    @GetMapping("/xml")
    @Operation(summary = "获取业务流程XML(兼容)")
    public R<String> getBusinessDiagramXml(
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String procId,
            @RequestParam(required = false) String instId) {
        String id = definitionId != null && !definitionId.isBlank() ? definitionId : procId;
        if (id == null || id.isBlank()) {
            id = instId;
        }
        if (id == null || id.isBlank()) {
            return R.fail("流程定义ID为空");
        }
        return R.ok("success", processDefinitionApplicationService.getDefinitionXml(id));
    }

    @PostMapping({"/node/callback", "/callback", "/node/event"})
    @Operation(summary = "业务图节点回跳(兼容)")
    public R<Map<String, Object>> nodeCallback(@RequestBody Map<String, Object> data) {
        String instId = stringValue(data.get("instId"), stringValue(data.get("procInstId"), null));
        String nodeId = stringValue(data.get("nodeId"), stringValue(data.get("stepId"), null));
        if (instId == null || instId.isBlank()) {
            return R.fail("流程实例ID为空");
        }
        if (nodeId == null || nodeId.isBlank()) {
            return R.fail("节点ID为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("instId", instId);
        payload.put("nodeId", nodeId);
        payload.put("stepId", nodeId);
        payload.put("event", stringValue(data.get("event"), "click"));
        payload.put("data", data);
        return R.ok(payload);
    }

    @GetMapping("/process")
    @Operation(summary = "流程图高亮(兼容)")
    public R<Map<String, Object>> highlightProcess(
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String procId,
            @RequestParam(required = false) String instId) {
        String id = definitionId != null && !definitionId.isBlank() ? definitionId : procId;
        if ((id == null || id.isBlank()) && instId != null && !instId.isBlank()) {
            id = instId;
        }
        if ((id == null || id.isBlank()) && (instId == null || instId.isBlank())) {
            return R.fail("流程定义ID为空");
        }

        List<org.flowable.engine.history.HistoricActivityInstance> historicActivitiesList = instId == null || instId.isBlank()
                ? List.of()
                : flowableEngineService.getHistoricActiveActivities(instId);
        List<String> historicActivities = historicActivitiesList.stream()
                .map(org.flowable.engine.history.HistoricActivityInstance::getActivityId)
                .toList();
        List<String> runningActivities = instId == null || instId.isBlank()
                ? List.of()
                : flowableEngineService.getRunningActiveActivities(instId);

        Set<String> mergedHighlights = new LinkedHashSet<>();
        mergedHighlights.addAll(historicActivities);
        mergedHighlights.addAll(runningActivities);

        List<Map<String, Object>> historyTimeline = instId == null || instId.isBlank()
                ? List.of()
                : flowableEngineService.getHistoricTaskTimeline(instId);
        List<Map<String, Object>> runningTimeline = instId == null || instId.isBlank()
                ? List.of()
                : flowableEngineService.getRunningTaskTimeline(instId);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("definitionId", id);
        payload.put("instId", instId);
        payload.put("svg", processDefinitionApplicationService.getDefinitionSvg(id));
        payload.put("highlightActivities", List.copyOf(mergedHighlights));
        payload.put("currentActivities", runningActivities);
        payload.put("historyActivities", historicActivities);
        payload.put("historyTimeline", historyTimeline);
        payload.put("runningTimeline", runningTimeline);
        payload.put("callbackUrl", "/workflow/workflow/business-diagram/node/callback");
        payload.put("rollbackUrl", "/workflow/workflow/business-diagram/node/callback");
        return R.ok(payload);
    }

    @PutMapping("/{id}/suspend")
    @Operation(summary = "挂起流程定义")
    public R<Void> suspend(@PathVariable String id) {
        // 20261017-R2B(R2-035)：引擎定义挂起/激活/删除无已注册权限点，内联管理员守卫
        assertDefinitionManageAdmin();
        processDefinitionApplicationService.suspend(id);
        return R.ok();
    }

    @PutMapping("/{id}/activate")
    @Operation(summary = "激活流程定义")
    public R<Void> activate(@PathVariable String id) {
        assertDefinitionManageAdmin();
        processDefinitionApplicationService.activate(id);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除流程定义")
    public R<Void> delete(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "false") boolean cascade) {
        assertDefinitionManageAdmin();
        processDefinitionApplicationService.delete(id, cascade);
        return R.ok();
    }

    @PostMapping("/deploy/{modelId}")
    @Operation(summary = "发布流程模型(兼容definition入口)")
    @SaCheckPermission("flow:model:deploy")
    public R<?> deployByModelId(@PathVariable String modelId) {
        Long resolvedId = resolveModelId(modelId);
        if (resolvedId == null) {
            throw new IllegalArgumentException("无法解析 modelId: " + modelId);
        }
        String result = flowModelApplicationService.deploy(resolvedId);
        if (result != null && result.startsWith("SKIP:")) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("deploymentId", result);
            payload.put("skipped", true);
            payload.put("message", "流程内容无变化，已跳过部署");
            return R.ok(payload);
        }
        return R.ok("success", result);
    }

    @PostMapping({"/undeploy/{modelId}", "/deleteDeployment/{modelId}"})
    @Operation(summary = "取消发布流程模型", description = "删除 Flowable 中已部署的流程定义，模型状态回退为草稿")
    @SaCheckPermission("flow:model:remove")
    public R<Void> undeployByModelId(@PathVariable String modelId) {
        // modelId 可能是 fe_wf_model.id（Long，数字），
        // 也可能是 Flowable processDefinitionId（String，如 "Process_xxx:1:7506"），
        // 甚至是 deployment.id（String，如 "7503"）或 deployment.name（如 "44444444444444 v4"）。
        // 这里统一做兼容解析，先按 fe_wf_model.id 查，失败再按 deploymentId 反查 deployment.category_ 找 modelKey。
        Long resolvedId = resolveModelId(modelId);
        if (resolvedId == null) {
            log.error("无法解析 modelId: {}", modelId);
            return R.fail("无法解析模型ID: " + modelId);
        }
        flowModelApplicationService.undeploy(resolvedId);
        return R.ok();
    }

    /**
     * 把前端传进来的 modelId 解析成 fe_wf_model.id（Long）。
     * 委托给 {@link ModelIdResolver}，这里保留壳是为了不破坏其它已写好的调用。
     */
    private Long resolveModelId(String modelId) {
        return modelIdResolver.resolve(modelId);
    }

    /**
     * 20261017-R2B(R2-035)：引擎定义挂起/激活/删除属管理动作。模块内无已注册的引擎定义
     * 权限点（新增需数据库菜单配置，否则全员 403），按 fix-spec 权限点决策规则③内联管理员守卫；
     * 部署/反部署/转换复用同模块已注册的 flow:model:deploy / flow:model:remove。
     */
    private void assertDefinitionManageAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new WorkflowBusinessException(403, "无权限执行流程定义管理操作，请联系管理员");
        }
    }

    @GetMapping("/{modelId:[a-zA-Z0-9_:\\-]+}/restore")
    @Operation(summary = "恢复流程模型(兼容definition入口)")
    public R<?> restoreModel(@PathVariable String modelId) {
        Long resolvedId = resolveModelId(modelId);
        if (resolvedId == null) {
            throw new IllegalArgumentException("无法解析 modelId: " + modelId);
        }
        return R.ok(flowModelApplicationService.restoreModel(resolvedId));
    }

    @PostMapping("/convert/{modelId}")
    @Operation(summary = "转换流程定义(兼容)")
    @SaCheckPermission("flow:model:deploy")
    public R<Map<String, Object>> convertDefinition(@PathVariable String modelId) {
        Long resolvedId = resolveModelId(modelId);
        if (resolvedId == null) {
            throw new IllegalArgumentException("无法解析 modelId: " + modelId);
        }
        String result = flowModelApplicationService.deploy(resolvedId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("deploymentId", result != null ? result : "");
        payload.put("definitionId", result != null ? result : "");
        payload.put("skipped", result != null && result.startsWith("SKIP:"));
        return R.ok(payload);
    }

    @GetMapping("/all")
    @Operation(summary = "获取全部流程定义(兼容)")
    public R<List<Map<String, Object>>> allDefinitions(
            @RequestParam(required = false) Long cateid,
            @RequestParam(required = false) Long categoryId) {
        Long category = categoryId != null ? categoryId : cateid;
        List<Map<String, Object>> list = processDefinitionApplicationService.getDefinitionList(category)
                .stream()
                .map(this::mapDefinitionVo)
                .collect(Collectors.toList());
        return R.ok(list);
    }

    @GetMapping("/count")
    @Operation(summary = "流程定义统计(兼容)")
    public R<Map<String, Object>> definitionCount(
            @RequestParam(required = false) Long cateid,
            @RequestParam(required = false) Long categoryId) {
        Long category = categoryId != null ? categoryId : cateid;
        List<ProcessDefinitionVO> list = processDefinitionApplicationService.getDefinitionList(category);
        long total = list.size();
        long suspended = list.stream().filter(v -> v.getStatus() != null && v.getStatus() != 1).count();
        long active = Math.max(0, total - suspended);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("total", total);
        payload.put("active", active);
        payload.put("suspended", suspended);
        return R.ok(payload);
    }

    @GetMapping("/apps")
    @Operation(summary = "应用中心流程列表(兼容)")
    public R<Map<String, Object>> processApps(
            @RequestParam(required = false) Long cateid,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword) {
        Long category = categoryId != null ? categoryId : cateid;
        List<Map<String, Object>> list = processDefinitionApplicationService.getDefinitionList(category).stream()
                .filter(v -> keyword == null || keyword.isBlank()
                        || (v.getProcName() != null && v.getProcName().contains(keyword))
                        || (v.getProcKey() != null && v.getProcKey().contains(keyword)))
                .map(this::mapDefinitionVo)
                .collect(Collectors.toList());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("list", list);
        payload.put("total", list.size());
        payload.put("authorized", true);
        return R.ok(payload);
    }

    @GetMapping("/statistics")
    @Operation(summary = "应用中心统计(兼容)")
    public R<Map<String, Object>> processAppStatistics(
            @RequestParam(required = false) Long cateid,
            @RequestParam(required = false) Long categoryId) {
        return definitionCount(cateid, categoryId);
    }

    @GetMapping("/dashboard")
    @Operation(summary = "应用首页看板(兼容)")
    public R<Map<String, Object>> processAppDashboard(
            @RequestParam(required = false) Long cateid,
            @RequestParam(required = false) Long categoryId) {
        Long category = categoryId != null ? categoryId : cateid;
        List<Map<String, Object>> apps = processDefinitionApplicationService.getDefinitionList(category).stream()
                .map(this::mapDefinitionVo)
                .collect(Collectors.toList());
        long total = apps.size();
        long suspended = apps.stream().filter(v -> Boolean.TRUE.equals(v.get("suspended"))).count();
        Map<String, Object> statistics = new LinkedHashMap<>();
        statistics.put("total", total);
        statistics.put("active", Math.max(0, total - suspended));
        statistics.put("suspended", suspended);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("apps", apps);
        payload.put("total", apps.size());
        payload.put("statistics", statistics);
        payload.put("components", List.of("statistics", "apps"));
        return R.ok(payload);
    }

    @PostMapping("/sort")
    @Operation(summary = "应用中心排序(兼容)")
    public R<Void> processAppSort(@RequestBody List<Map<String, Object>> items) {
        return R.ok();
    }

    /**
     * 获取流程定义扩展详情（兼容占位接口，icon/color/defaultUrgency 恒为 null）。
     * 与 {@link #saveDefinitionExt} 成对，同样不读写任何扩展字段，详见该方法注释。
     */
    @GetMapping("/{id:[a-zA-Z0-9_:\\-]+}/ext")
    @Operation(summary = "获取流程定义扩展详情(兼容)")
    public R<Map<String, Object>> definitionExt(@PathVariable String id) {
        ProcessDefinitionVO vo = processDefinitionApplicationService.getDefinition(id);
        Map<String, Object> payload = mapDefinitionVo(vo);
        payload.put("definitionId", id);
        payload.putIfAbsent("icon", null);
        payload.putIfAbsent("color", null);
        payload.putIfAbsent("defaultUrgency", null);
        payload.put("externalUse", Boolean.FALSE);
        return R.ok(payload);
    }

    /**
     * 保存流程定义扩展信息（兼容占位接口，当前<b>不落库</b>）。
     *
     * <p>20261017-chenweihua 现状说明（改动前是纯空实现，此处补注释避免后来者误判为「已实现」）：
     * <ul>
     *   <li>方法体只校验 {@code definitionId} 非空，随后直接 {@code return R.ok()}，
     *       请求里的 icon / color / defaultUrgency / formId / externalUse <b>全部丢弃</b>，
     *       没有任何 UPDATE 语句，也不写 fe_wf_process_definition 或 fe_wf_model。</li>
     *   <li>前端无调用点：{@code fetchSaveDefinitionExt} / {@code fetchDefinitionExtDetail}
     *       在 oa-web 全仓未被引用，因此当前无人踩到这个「静默成功」。</li>
     *   <li>对应的 GET {@code /ext}（{@link #definitionExt}）同样是占位：
     *       icon/color/defaultUrgency 恒为 null，externalUse 恒 false。</li>
     * </ul>
     *
     * <p><b>为什么保留而不是删除</b>：该路径是对齐旧版流程定义中心 REST 契约的一部分，
     * 外部系统/旧版前端可能仍按契约调用。删除会让这些调用方拿到 404；
     * 保留空壳 + 显式注释，调用方仍能拿到与旧版一致的响应结构。</p>
     *
     * <p><b>维护提示</b>：若将来要把 icon/color 等真正落库，必须同时改造 GET /ext
     * （否则会出现「写得进、读不回来」）以及前端 {@code ProcessDefAddModal} 的回显逻辑，
     * 不能只改这一侧。</p>
     */
    @PutMapping("/ext")
    @Operation(summary = "保存流程定义扩展信息(兼容占位，不落库)", description = "当前为空实现：仅校验 definitionId 非空后返回成功，icon/color/defaultUrgency/formId/externalUse 不会写入数据库")
    public R<Void> saveDefinitionExt(@RequestBody Map<String, Object> data) {
        Object definitionId = data.get("definitionId");
        if (definitionId == null || String.valueOf(definitionId).isBlank()) {
            return R.fail("definitionId不能为空");
        }
        return R.ok();
    }

    @GetMapping("/key/{key}")
    @Operation(summary = "获取最新流程定义", description = "根据流程Key获取最新版本的流程定义")
    public R<ProcessDefinitionVO> getDefinitionByKey(
            @Parameter(description = "流程Key") @PathVariable String key) {
        ProcessDefinitionVO procInfo = processDefinitionApplicationService.getDefinitionByKey(key);
        return R.ok(procInfo);
    }

    @GetMapping("/key/{key}/versions")
    @Operation(summary = "获取流程版本列表", description = "根据流程Key获取所有版本的流程定义")
    public R<List<ProcessDefinitionVO>> getVersions(
            @Parameter(description = "流程Key") @PathVariable String key) {
        List<ProcessDefinitionVO> versions = processDefinitionApplicationService.getVersions(key);
        return R.ok(versions);
    }

    @GetMapping("/model/{modelId}/versions")
    @Operation(summary = "根据模型ID获取流程版本列表", description = "通过 modelId 查 modelKey，再获取所有版本")
    public R<List<ProcessDefinitionVO>> getVersionsByModelId(
            @Parameter(description = "模型ID") @PathVariable String modelId) {
        List<ProcessDefinitionVO> versions = processDefinitionApplicationService.getVersionsByModelId(modelId);
        return R.ok(versions);
    }

    private String stringValue(Object value, String fallback) {
        return value == null ? fallback : value.toString();
    }

    private Map<String, Object> mapDefinitionVo(ProcessDefinitionVO vo) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", vo.getProcId());
        row.put("procId", vo.getProcId());
        row.put("key", vo.getProcKey());
        row.put("procKey", vo.getProcKey());
        row.put("name", vo.getProcName());
        row.put("procName", vo.getProcName());
        row.put("version", vo.getVersion());
        row.put("description", vo.getDescription());
        row.put("categoryId", vo.getCateid() == null ? null : String.valueOf(vo.getCateid()));
        row.put("cateid", vo.getCateid());
        row.put("category", vo.getCategory());
        row.put("formId", vo.getFormId());
        row.put("formName", vo.getFormName());
        row.put("suspended", vo.getStatus() != null && vo.getStatus() != 1);
        row.put("status", vo.getStatus());
        row.put("createTime", vo.getCreateTime());
        row.put("updateTime", vo.getUpdateTime());
        return row;
    }
}
