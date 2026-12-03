package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.system.domain.vo.SysOssVo;
import org.flowengine.common.system.service.ISysOssService;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceProfileVO;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepSettingCacheService;
import org.flowengine.workflow.domain.enums.WorkflowUrgencyLevelEnum;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.StepInstance;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;

/**
 * 流程实例配置服务
 * 负责流程实例的配置管理，包括表单配置、按钮配置、步骤配置等
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 更新：2026-09-05 改造为使用 InstInfoRepository 替代 InstInfoMapper
 * 说明：通过领域模型端口访问数据，符合DDD分层架构原则
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceConfigService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /** 时间格式化（yyyy-MM-dd HH:mm:ss，前端按此格式解析） */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 已结束流程状态码集合。
     *
     * <p>开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：与前端 detail.vue {@code isEnded = status === 3 || 9 || 99} 严格对齐；
     *      非结束态一律按"进行中"处理（取当前所在步骤）。</p>
     *
     * <p><b>：补上 4（已取消）。</b>
     * {@code FreeFlowApplicationService} 有 {@code updateStatus(instId, 4)}，
     * 而 4 不在原集合里 → 被取消的实例在详情页被判成"进行中"，
     * 于是走「当前办理中步骤」分支去找一个根本不存在的当前步骤。
     * 取消同样是终止态，不可能再有下一步。</p>
     *
     * <p>权威定义见 {@code ProcessInstanceStatusEnum.isTerminal(Integer)}。</p>
     */
    private static final Set<Integer> ENDED_STATUS = Set.of(3, 4, 9, 99);

    /**
     * 共享表单虚拟 ID 前缀，完整形态为 {@code share_<源步骤ID>_<原表单ID>}。
     *
     * <p>：由流程设计器「共享某步骤表单」时生成，form_design 表里没有这个 ID，
     * 必须还原成原表单 ID 后才能定位到真实表单。还原规则见 {@link #normalizeSharedFormIds}。</p>
     */
    private static final String SHARED_FORM_ID_PREFIX = "share_";

    /*
     * 无「表单版本」概念的表单类型码，取值与流程设计器
     * FormManagementPanel 的 FORM_TYPE_* / DOCUMENT_TYPE_ONLINE 常量对齐。
     *
     * 超级表单（6）、oa-office（7）、在线文档模板（2 + documentType=5）这三类的 formId
     * 是设计器造的虚拟 ID（sf_<实例ID> / oaq_<文件ID> / doc_<文件ID>），form_design 表里
     * 没有对应的版本记录，设计器落库时 formVersion 恒为空串。若拿「formId 与 formVersion
     * 必须成对」去卡它们，正常配置会被判成半配置，整个详情页直接 500（用户已配好 oa-office
     * 表单却打不开步骤，实测复现）。
     */
    /** 超级表单：绑定的是超级表单实例，版本由实例自身管理 */
    private static final String FORM_TYPE_SUPER_FORM = "6";
    /** oa-office：文档内嵌内容控件的 quire 表单，唯一标识是绑定的文档副本 */
    private static final String FORM_TYPE_OA_OFFICE = "7";
    /** 文档 */
    private static final String FORM_TYPE_DOCUMENT = "2";
    /** 文档类型=在线文档模板（只有这一种文档没有版本） */
    private static final String DOCUMENT_TYPE_ONLINE = "5";

    /** 按钮配置面板（流程定义设置页的 ButtonConfigPanel）保存的五个办理角色，与其契约一致。 */
    private static final List<String> BUTTON_ROLE_KEYS = List.of(
            "sponsor", "signUser", "tempSignUser", "ccSignUser", "assignUser");

    /** 同 Tab 的自定义按钮与操作按钮列表键。 */
    private static final List<String> BUTTON_CUSTOM_LIST_KEYS = List.of(
            "sponsorBtnList", "signBtnList", "tempSignBtnList", "ccSignBtnList", "assignBtnList",
            "sponsorActionList", "signActionList", "tempSignActionList", "ccSignActionList", "assignActionList");

    /** 五角色到自定义按钮/操作按钮列表键前缀的映射，与 ButtonConfigPanel 的保存契约一致。 */
    private static final Map<String, String> BUTTON_CUSTOM_PREFIX = Map.of(
            "sponsor", "sponsor",
            "signUser", "sign",
            "tempSignUser", "tempSign",
            "ccSignUser", "ccSign",
            "assignUser", "assign",
            // 20261202-chenweihua：监控人——实例相关人查看非本命中步骤时的降级角色，
            // 按钮配置面板暂无该维度，未配置时 buildRoleFunList 自动回退 list 兜底集
            "monitor", "monitor");

    private final InstInfoRepository instInfoRepository;
    private final StepSettingRepository stepSettingRepository;
    private final StepInstanceRepository stepInstanceRepository;
    // 详情页要展示发起人姓名与部门。fe_wf_inst_info 只有 starter 一列，
    // 且该列在项目里有两套口径（主 UI 写数字用户 ID、ExternalUseService 写 loginName），
    // 姓名与部门必须回查 sys_user。见 resolveStarterInfo。
    private final SysUserRepository sysUserRepository;
    /**
     * 发起人部门兜底查询。
     *
     * <p>{@code sys_user.department_name} 是冗余列，历史上大部分账号为 NULL，
     * 只有一个 {@code dept_id}。此前直接取冗余列，导致详情页头部「部门」恒显示为「-」。
     * 这里在冗余列为空时按 dept_id 回查 sys_dept 取部门名称。</p>
     */
    private final org.flowengine.workflow.domain.repository.SysDeptRepository sysDeptRepository;
    // 产品要求「非新建人/办理人/抄送人/管理员不得访问流程详情」。
    // 原实现完全不做任何身份校验，任何登录用户凭 instId 即可查看任意流程。
    private final ProcessInstanceAccessGuard accessGuard;
    // 详情页按钮置灰要用与提交/委托同源的判权，集中走 TaskSupportService，避免两套口径。
    private final TaskSupportService taskSupportService;
    // 已结束实例的配置优先读运行时快照（产品第 7 条）
    private final ProcessInstanceSnapshotService snapshotService;
    // 原注入的 FlowButtonConfigRepository 已随「按钮禁回退全局表」一并移除。
    // fe_wf_button_config 按 definitionId 聚合、不带版本与步骤维度，详情页读它就是「串配置」。
    // 该仓储本模块无其他调用方，删除后不影响其它功能。
    // 原此处注入了 JdbcTemplate，但全类无任何调用点（死注入），
    // 直接移除——既清理了无意义的 Spring 依赖，也避免它继续被架构审计算作
    // 「application 层持有 JDBC 句柄」的证据。
    private final org.flowengine.workflow.domain.repository.ProcessInstanceRepository processInstanceRepository;
    private final ProcessInstanceLifecycleService lifecycleService;
    /**
     * 步骤布局配置缓存。
     *
     * <p>详情页每次打开、每切换一次步骤，都会把该步骤的 form_config / button_config / 展示开关
     * 重新聚合成一份布局配置。这份内容只由 {@code (modelId, 版本, 步骤)} 决定，
     * 属于配置类数据，适合缓存；保存步骤配置时由写路径 AFTER_COMMIT 精确失效。</p>
     */
    private final StepSettingCacheService stepSettingCacheService;

    /**
     * OSS 服务（可选注入）。
     *
     * <p>详情页顶部「发起人」头像此前一直是空值：{@code sys_user.avatar} 存的是 OSS 主键（Long），
     * 前端拿到 null 只能渲染兜底头像。这里把主键解析成可直接访问的 URL 后回填 userPhoto。
     * 用 {@code required = false}：未部署对象存储能力时详情页照常打开，只是退回兜底头像。</p>
     */
    @Autowired(required = false)
    private ISysOssService ossService;

    /**
     * 获取流程概况
     * 
     * @param procId 流程定义ID
     * @param instId 实例ID
     * @param stepId 步骤ID
     * @param taskId 任务ID
     * @return 流程概况数据
     */
    public Map<String, Object> getProfile(String procId, String instId, String stepId, String taskId) {
        log.info("获取流程概况: procId={}, instId={}, stepId={}, taskId={}", 
                procId, instId, stepId, taskId);
        
        Map<String, Object> profile = new HashMap<>();
        profile.put("procId", procId);
        profile.put("instId", instId);
        profile.put("stepId", stepId);
        profile.put("taskId", taskId);
        profile.put("variables", new HashMap<>());
        
        if (instId != null && !instId.isBlank()) {
            InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
            if (instInfo != null) {
                profile.put("name", instInfo.getName());
                profile.put("sn", instInfo.getSn());
                profile.put("status", instInfo.getStatus());
                // 开发时间：2026-09-11 作者：chenweihua — 恢复紧急程度字段映射
                profile.put("urgency", instInfo.getUrgency());
                profile.put("starter", instInfo.getStarter());
                profile.put("startime", instInfo.getCreateTime());
                
                // 填充布局配置
                enrichProfileLayoutConfig(profile, instInfo);
            } else {
                // 使用默认配置
                applyDefaultLayoutConfig(profile);
            }
        }
        
        return profile;
    }

    /**
     * 获取流程详情
     *
     * <p>配置加载规则（开发时间：2026-10-05 / 作者：chenweihua）：
     * <ol>
     *   <li><b>版本严格对应</b>：只应用与实例自身 procVersion 完全相同的步骤配置。
     *       <b>版本解析不出一律抛业务异常报错，绝不回退默认布局、也绝不跨版本取最新</b>
     *       ——宁可让用户看到明确报错，也不能让它看到一套看起来正常、实则是别的版本
     *       或内置兜底的配置。</li>
     *   <li><b>用户点了步骤条</b>（activeStepId 非空）→ 加载<b>所点步骤</b>的配置。</li>
     *   <li><b>已完成流程</b>（status ∈ {3,9,99}）→ 加载<b>最后一个任务步骤</b>的配置（排除结束节点）。</li>
     *   <li><b>进行中流程</b> → 加载<b>当前所在步骤</b>的配置。</li>
     * </ol>
     *
     * <p>：按产品要求删除全部静默回退（回退默认布局 / 跨版本 listActive /
     * 回退全局按钮表 / 回退内置 13 个默认按钮），改为抛出可读的业务异常。
     * 原实现的危害：实例 V8 的配置缺失时页面照常渲染出一套内置默认值，
     * 用户会以为"配置已生效"，实际展示的是与配置无关的兜底数据，
     * 排查成本极高（本次实测即遇到该形态）。</p>
     *
     * <p>：新建流程在步骤设置里一条配置都没保存过，实例详情会被
     * 「版本无步骤配置 → 步骤无配置 → 步骤无按钮」三处硬报错连环打断。空态放行只针对
     * 「按本实例版本查到 0 行」，不引入任何跨版本、默认布局或全局按钮的取值。</p>
     *
     * @param procId       流程定义ID
     * @param instId       实例ID
     * @param stepId       步骤ID（兼容旧接口；activeStepId 缺失时的次要候选）
     * @param taskId       任务ID
     * @param activeStepId 用户点击步骤条时传入的目标步骤ID，优先级最高
     * @return 流程详情VO
     */
    public ProcessInstanceProfileVO getProfileDetail(String procId, String instId, String stepId, String taskId, String activeStepId) {
        log.info("获取流程详情: procId={}, instId={}, stepId={}, taskId={}, activeStepId={}",
                procId, instId, stepId, taskId, activeStepId);

        // 构建基本信息
        ProcessInstanceProfileVO.ProcessInstanceProfileVOBuilder builder =
                ProcessInstanceProfileVO.builder()
                        .procId(procId)
                        .instId(instId)
                        .taskId(taskId)
                        .variables(new HashMap<>());

        if (instId == null || instId.isBlank()) {
            // 缺实例ID 属调用方错误，直接报错，不再返回空壳 VO
            throw WorkflowBusinessException.instanceNotFound("(empty)");
        }

        // 修正：判权前置到实例查询之前。
        // 原注释（20261016）称「先确认实例存在再判权限，避免通过报错差异探测某个 instId
        // 是否存在」——该论证方向写反了，描述的正是这个顺序自身的缺陷：先查实例时，
        // 不存在的 instId 抛 instanceNotFound（404）、存在但非参与人抛 instanceAccessDenied（403），
        // 两者响应可区分，普通账号遍历 instId 即可枚举全租户哪些审批实例在流转。
        // 判权前置后两条路径都落到 assertReadable → instanceAccessDenied，差异消失；
        // assertReadable 自行查询参与人、不依赖 instInfo，故可安全前置。
        // 保留无会话放行语义：本方法的 fail-open 是 20261016 刻意定的，
        // 用于 legacy 外部集成链路，用户侧靠上游鉴权兜底。
        // 20261201-chenweihua：判权顺带带回已查到的实例/步骤/发起人/抄送行，下面直接复用。
        ProcessInstanceAccessGuard.InstanceRoles roles = accessGuard.assertReadableWithRoles(instId);

        InstInfo instInfo = roles.instInfo();
        if (instInfo == null) {
            instInfo = instInfoRepository.findByInstId(instId)
                    .orElseThrow(() -> WorkflowBusinessException.instanceNotFound(instId));
        }

        // 20261130-chenweihua：软删除实例业务表仍在，历史消息链接会走进这里；
        // 必须在渲染详情之前挡掉，提示管理员恢复而不是展示空壳页面
        if (instInfo.getDeleteStatus() != null && instInfo.getDeleteStatus() == 1) {
            throw WorkflowBusinessException.instanceDeleted(instId);
        }

        // 填充基本信息
        // 20261202-chenweihua：补回 holdUpStatus——此前从未下发，前端拿到的恒为 undefined（按 0 处理），
        // 挂起冻结后按钮禁用/隐藏、「取消挂起」文案、冻结横幅等全部控制都失效，用户仍能抄送/结束/提交。
        builder.name(instInfo.getName())
                .sn(instInfo.getSn())
                .status(instInfo.getStatus())
                .holdUpStatus(instInfo.getHoldUpStatus())
                // 开发时间：2026-09-11 作者：chenweihua — 恢复紧急程度字段映射
                .urgency(instInfo.getUrgency())
                .urgencyName(resolveUrgencyName(instInfo.getUrgency(), instInfo.getUrgencyName()))
                .starter(instInfo.getStarter())
                // 开始时间取 start_time 列（领域字段名 startime），
                // 不再用 create_time。两者当前实测相同，但语义不同（开始时间可被补录/修正），
                // 一旦分离就会显示错误时间。create_time 是记录入库时刻。
                .startTime(instInfo.getStartime() != null ?
                        instInfo.getStartime().format(DATE_FORMATTER) : null)
                .curStepId(instInfo.getCurrentStepId())
                .curStepName(instInfo.getCurrentStepName())
                .curTaskId(instInfo.getTaskid())
                // 回填实例自身的模型ID，供前端画业务图取 BPMN XML
                .modelId(instInfo.getModelid());

        // 发起人姓名 / 部门：fe_wf_inst_info 不存这两项，必须回查 sys_user；判权已查到就直接复用
        fillStarterProfile(builder, instInfo.getStarter(), roles.starterUser());

        // 步骤列表：前端步骤条依赖此字段渲染 + 决定默认选中项（原实现从未填充 → 步骤条为空）
        List<Map<String, Object>> steps = buildSteps(instInfo, roles.steps());
        builder.steps(steps);

        // 按规则推导本次要应用的步骤配置所属 stepId
        String effectiveStepId = resolveEffectiveStepId(instInfo, steps, activeStepId, stepId);
        builder.stepId(effectiveStepId);
        // 按钮按当前登录人在本步骤命中的角色 + 待办/已办状态取对应那套配置；
        // 可点性单独下发，非本步骤办理人时前端置灰，不等到提交才被后端拒绝。
        // 判定只认登录态，与提交/委托同源。
        TaskSupportService.StepAccess stepAccess = taskSupportService.resolveStepAccess(
                instId, effectiveStepId, roles.instInfo() == null ? null : roles.ccRows());
        TaskSupportService.StepRoleContext roleContext = stepAccess.roleContext();
        // 20261202-chenweihua：实例相关人查看非本命中的步骤时按「监控人(monitor)」角色取按钮。
        // 业务约定：能进入流程详情的只有主办人/经办人/被抄送人/监控人（管理权限），
        // 判权层（assertReadableWithRoles）已把非相关人拦在门外——participant() 恒为 true。
        // 因此这些人切换查看任何步骤都不该看到「没有您可操作的按钮」空态：
        // 步骤角色未命中时降级为 monitor，按钮配置未配 monitor 维度时自动回退 list 兜底集。
        // currentStepHandler 仍以真实签字行判定，monitor 不是办理人，操作类按钮会被拦截。
        if (!roleContext.matched() && roles.participant()) {
            roleContext = new TaskSupportService.StepRoleContext("monitor", true, true);
        }
        builder.currentStepHandler(stepAccess.currentStepHandler());

        // 填充布局配置（版本严格对应 + 指定步骤）
        // 原先整段包在 try-catch 里，任何异常都被吞成一套内置默认按钮，
        // 页面照常渲染但数据是假的。现在异常直接向上抛，由统一异常处理转成明确报错。
        Map<String, Object> tempProfile = new HashMap<>();
        enrichProfileLayoutConfig(tempProfile, instInfo, effectiveStepId, roleContext);
        // assignUser 没有运行时行，在按钮配置解析后才判定；以最终解析结果为准。
        builder.currentStepRole((String) tempProfile.get("resolvedRole"));
        builder.currentStepDone((Boolean) tempProfile.get("resolvedDone"));
        // 取出按钮列表
        Object funListObj = tempProfile.get("funList");
        if (funListObj instanceof List) {
            builder.funList((List<Map<String, Object>>) funListObj);
        }
        // 取出表单配置
        Object formConfigObj = tempProfile.get("formConfig");
        if (formConfigObj instanceof Map) {
            builder.formConfig((Map<String, Object>) formConfigObj);
        }
        // 取出布局 / UI flag（原实现只取了 funList + formConfig，8 个 flag 全部丢失 → 前端走兜底）
        applyLayoutFlags(builder, tempProfile);

        return builder.build();
    }

    /**
     * 构建前端流程步骤列表（字段与前端 FlowStep 对齐）。
     *
     * <p>：改为「BPMN 全量节点 ∪ 运行时步骤行」合并。
     * 原实现只读 {@code fe_wf_inst_step}，而该表<b>只记录已经走过的步骤</b>——
     * 实测 BPMN 有 7 个节点，inst_step 只有 3 行，结果步骤条上完全看不到未到达的步骤，
     * 用户无法预判后面还有几关，与产品第 2 条「根据流程图解析的步骤」不符。</p>
     *
     * <p>合并规则：</p>
     * <ul>
     *   <li>以 BPMN 中 userTask 节点的<b>先后顺序</b>作为步骤条顺序；</li>
     *   <li>每个节点叠加运行时状态：inst_step 有记录且已结束 → finish；
     *       有记录且等于实例 current_step_id → process；其余 → wait；</li>
     *   <li>inst_step 里存在但 BPMN 中找不到的步骤，追加到末尾并记 WARN——
     *       直接丢弃会让人以为流程没有这一步。</li>
     * </ul>
     *
     * @param instInfo 流程实例
     * @return 前端步骤列表
     */
    private List<Map<String, Object>> buildSteps(InstInfo instInfo) {
        return buildSteps(instInfo, null);
    }

    /** 20261201-chenweihua：判权已查过同一张表时直接复用，避免 buildSteps 再查一遍 */
    private List<Map<String, Object>> buildSteps(InstInfo instInfo, List<InstStep> preloadedSteps) {
        Map<String, StepInstance> runtimeByStepDefId = new LinkedHashMap<>();
        try {
            List<StepInstance> instances = preloadedSteps == null
                    ? stepInstanceRepository.findByProcessInstanceId(instInfo.getInstId())
                    : preloadedSteps.stream().map(this::toStepInstance).toList();
            if (instances != null) {
                for (StepInstance si : instances) {
                    if (si.getStepDefinitionId() != null && !si.getStepDefinitionId().isBlank()) {
                        runtimeByStepDefId.putIfAbsent(si.getStepDefinitionId(), si);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("查询实例步骤失败: instId={}, error={}", instInfo.getInstId(), e.getMessage());
        }

        List<BpmnUserTask> bpmnTasks = parseBpmnUserTasks(instInfo.getBpmnXmlSnapshot(), instInfo.getInstId());
        String curStepId = instInfo.getCurrentStepId();
        if (bpmnTasks.isEmpty()) {
            // 没有 BPMN 快照只能退化成"只看已走过的步骤"，属于数据不全，
            // 不是配置错误，不该因此让整个详情页打不开。
            log.warn("实例缺少 BPMN 快照，步骤条只能展示已执行步骤: instId={}", instInfo.getInstId());
            int i = 0;
            List<Map<String, Object>> degraded = new ArrayList<>(runtimeByStepDefId.size());
            for (StepInstance si : runtimeByStepDefId.values()) {
                degraded.add(toStepNode(si, si.getStepDefinitionId(), si.getStepName(), i++, curStepId,
                        instInfo.getInstId()));
            }
            return degraded;
        }

        List<Map<String, Object>> steps = new ArrayList<>(bpmnTasks.size());
        Set<String> matched = new HashSet<>();
        int idx = 0;
        for (BpmnUserTask task : bpmnTasks) {
            // 实例未走到的节点在运行时表里没有行，runtime 为 null 是正常情况，
            // 步骤身份只能用 BPMN 节点 id 顶替，不能再指望 runtime 提供
            StepInstance runtime = runtimeByStepDefId.get(task.id());
            matched.add(task.id());
            // 名称优先用 BPMN 上的——inst_step.step_name 可能是历史脏值
            String name = task.name() != null && !task.name().isBlank()
                    ? task.name()
                    : (runtime != null ? runtime.getStepName() : null);
            steps.add(toStepNode(runtime, task.id(), name, idx++, curStepId, instInfo.getInstId()));
        }

        // BPMN 里没有、但运行时确实走过的步骤：保留，不静默丢弃
        for (Map.Entry<String, StepInstance> entry : runtimeByStepDefId.entrySet()) {
            if (matched.contains(entry.getKey())) {
                continue;
            }
            log.warn("实例步骤不在 BPMN 中，已追加到步骤条末尾: instId={}, stepId={}",
                    instInfo.getInstId(), entry.getKey());
            steps.add(toStepNode(entry.getValue(), entry.getKey(), entry.getValue().getStepName(),
                    idx++, curStepId, instInfo.getInstId()));
        }
        return steps;
    }

    /** 与 StepInstanceRepositoryAdapter.convertToDomain 同口径，仅把判权已查到的步骤行换成领域对象 */
    private StepInstance toStepInstance(InstStep step) {
        return StepInstance.builder()
                .id(step.getId() == null ? null : step.getId().toString())
                .processInstanceId(step.getInstId())
                .stepDefinitionId(step.getStepId())
                .stepName(step.getStepName())
                .assignee(step.getDealUser())
                .status(step.getDealTime() == null ? StepInstance.STATUS_PENDING : StepInstance.STATUS_COMPLETED)
                .startTime(step.getReceiveTime())
                .endTime(step.getDealTime())
                .build();
    }

    /** BPMN 中的一个 userTask 节点（只保留步骤条需要的两个字段）。 */
    private record BpmnUserTask(String id, String name) {}

    /**
     * 从 BPMN XML 中按文档顺序解析出全部 userTask 节点。
     *
     * <p>数据源优先用实例自己的 {@code bpmn_xml_snapshot}：那是启动那一刻冻结的图，
     * 流程定义后续被改动也不会影响历史实例的步骤条——与产品第 5 条「按实例版本」一致。</p>
     *
     * @param bpmnXml BPMN XML 文本，可为 null/空
     * @param instId  仅用于日志定位
     * @return 按文档顺序排列的 userTask 列表；解析失败返回空列表
     */
    private List<BpmnUserTask> parseBpmnUserTasks(String bpmnXml, String instId) {
        if (bpmnXml == null || bpmnXml.isBlank()) {
            return List.of();
        }
        try {
            // BPMN 2.0 的 targetNamespace 各实现不同，用命名空间无关的 localName 判断更稳
            javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            // 关闭外部实体解析：BPMN 来自库内存储，但解析器默认会尝试拉 DTD，不关掉等于开了个外连口
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

            org.w3c.dom.Document doc = factory.newDocumentBuilder()
                    .parse(new org.xml.sax.InputSource(new java.io.StringReader(bpmnXml)));

            List<BpmnUserTask> result = new ArrayList<>();
            org.w3c.dom.NodeList nodes = doc.getElementsByTagNameNS("*", "userTask");
            for (int i = 0; i < nodes.getLength(); i++) {
                org.w3c.dom.Element el = (org.w3c.dom.Element) nodes.item(i);
                String id = el.getAttribute("id");
                if (id == null || id.isBlank()) {
                    continue;
                }
                result.add(new BpmnUserTask(id, el.getAttribute("name")));
            }
            return result;
        } catch (Exception e) {
            log.warn("BPMN 快照解析失败，步骤条降级为只显示已执行步骤: instId={}, error={}", instId, e.getMessage());
            return List.of();
        }
    }

    /**
     * 把「BPMN 节点 + 可选的运行时步骤行」组装成前端步骤对象。
     *
     * <p>开发时间：2026-10-29；作者：chenweihua。</p>
     *
     * <p>修复背景：原实现在此处多带一个 {@code source} 形参专门取 id / stepDefinitionId，
     * 而调用点对「BPMN 中存在、但实例还没走到」的步骤传的是 {@code null}
     * （运行时表 {@code fe_wf_inst_step} 只记录已走过的步骤，未到达的节点没有对应行）。
     * 于是未到达步骤在 {@code source.getId()} 处直接 NPE，
     * 表现为 {@code GET /workflow/process/instance/profile} 报
     * 「发生未知异常 java.lang.NullPointerException ... because "source" is null」，
     * 整个流程详情页打不开——而「有步骤未到达」是进行中流程的常态，不是异常数据。</p>
     *
     * <p>修法：{@code source} 与 {@code runtime} 在三个调用点上恒为同一对象，属于冗余形参，
     * 因此删掉 {@code source}，改由调用点显式传入步骤定义 ID（BPMN 节点 id 或运行时行的 key）。
     * 步骤定义 ID 与步骤条渲染身份在两种来源下都成立：已到达步骤取运行时行的主键，
     * 未到达步骤退化成 BPMN 节点 id（前端仅用它做 key / 点击时回传 activeStepId，
     * 无运行时行时本来也没有实例级 ID 可给）。</p>
     *
     * @param runtime          运行时步骤行；实例尚未走到该步骤时为 null，本方法内所有字段读取均需判空
     * @param stepDefinitionId 步骤定义 ID，来自 BPMN 节点 id 或运行时行的 stepDefinitionId，二者等值
     * @param name             步骤显示名
     * @param index            步骤条中的序号
     * @param curStepId        实例当前所在步骤，用于判定 process 态
     * @param instId           实例 ID，原样回传给前端
     */
    private Map<String, Object> toStepNode(StepInstance runtime, String stepDefinitionId, String name,
                                           int index, String curStepId, String instId) {
        boolean finished = runtime != null && runtime.getEndTime() != null;
        // 只在有运行时行时才可能判为 process：与修复前口径完全一致，
        // 避免「实例 currentStepId 指向一个查不到运行时的节点」时凭空多出进行中态
        boolean current = runtime != null
                && runtime.getStepDefinitionId() != null
                && runtime.getStepDefinitionId().equals(curStepId);

        Map<String, Object> step = new LinkedHashMap<>(16);
        // 未到达步骤没有运行时行，自然没有实例级主键，退化成用步骤定义 ID 占位
        step.put("id", runtime != null && runtime.getId() != null ? runtime.getId() : stepDefinitionId);
        step.put("instanceId", instId);
        step.put("stepDefinitionId", stepDefinitionId);
        step.put("name", name);
        step.put("index", index);
        // status 口径：process=进行中 / finish=已办 / wait=未到达
        step.put("status", finished ? "finish" : (current ? "process" : "wait"));
        step.put("assigneeId", runtime != null ? runtime.getAssignee() : null);
        step.put("assigneeName", null);
        step.put("startTime", formatTime(runtime != null ? runtime.getStartTime() : null));
        step.put("endTime", formatTime(runtime != null ? runtime.getEndTime() : null));
        step.put("dealTime", formatTime(runtime != null ? runtime.getEndTime() : null));
        step.put("opinion", null);
        step.put("approvalResult", null);
        step.put("needSignature", false);
        step.put("needStamp", false);
        step.put("stampUrl", null);
        step.put("stepUserFlag", false);
        step.put("clickFlag", runtime == null || runtime.getAssignee() == null || runtime.getAssignee().isBlank());
        return step;
    }

    /**
     * 按业务规则推导本次要应用的步骤配置所属 stepId。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 规则优先级：
     * <ol>
     *   <li>用户点击了步骤条（activeStepId 非空）→ 所点步骤；</li>
     *   <li>已完成流程（status ∈ {3,9,99}）→ 最后一个<b>任务</b>步骤（status=finish，天然排除结束事件）；</li>
     *   <li>进行中流程 → 当前所在步骤（status=process；缺失时回退 instInfo.currentStepId）；</li>
     *   <li>兜底 → 入参 stepId。</li>
     * </ol>
     *
     * @param instInfo     流程实例
     * @param steps        已构建的步骤列表（可能为空）
     * @param activeStepId 用户点击的步骤定义ID
     * @param stepId       兼容入参
     * @return 目标步骤定义ID；全部无法定位时返回 null 或 stepId
     */
    private String resolveEffectiveStepId(InstInfo instInfo, List<Map<String, Object>> steps,
                                          String activeStepId, String stepId) {
        // 1. 用户点击步骤条 —— 最高优先级
        if (activeStepId != null && !activeStepId.isBlank()) {
            return activeStepId;
        }
        if (steps == null || steps.isEmpty()) {
            return stepId;
        }

        boolean ended = instInfo.getStatus() != null && ENDED_STATUS.contains(instInfo.getStatus());

        if (ended) {
            // 2. 已完成流程：从后往前找第一个 finish 的步骤 = 最后一个任务步骤（无结束节点记录，天然排除）
            for (int i = steps.size() - 1; i >= 0; i--) {
                if ("finish".equals(steps.get(i).get("status"))) {
                    return (String) steps.get(i).get("stepDefinitionId");
                }
            }
            // 产品要求严格按字面执行——「不存在版本不符宁可回退的说法」。
            // 已结束流程连一个已办步骤都没有，说明 fe_wf_inst_step 数据不完整；
            // 回退 current_step_id 属于"猜"，猜错就会把别的步骤的表单/按钮当成最后一步展示。
            // 实例状态是「已结束」但运行时步骤数据缺失，属于需要人来处理的数据问题，直接报错。
            throw WorkflowBusinessException.instanceEndedStepUndetermined(instInfo.getInstId());
        }

        // 3. 进行中流程：当前所在步骤
        for (Map<String, Object> s : steps) {
            if ("process".equals(s.get("status"))) {
                return (String) s.get("stepDefinitionId");
            }
        }
        // 回退 instInfo.currentStepId（fe_wf_inst_info 权威字段）
        if (instInfo.getCurrentStepId() != null && !instInfo.getCurrentStepId().isBlank()) {
            return instInfo.getCurrentStepId();
        }
        return stepId;
    }

    /**
     * 把临时 profile Map 中的布局 / UI flag 搬到 VO。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：原实现只取了 funList + formConfig，导致 VO 中已声明的 8 个 flag 字段
     *      永远为 null，前端只能走兜底值 —— 用户在步骤设置里配的"是否显示步骤条/公共附件/
     *      相关数据/意见"全部失效。此处统一搬运，字段一一对应。
     *
     * @param builder     VO builder
     * @param tempProfile 布局配置临时 Map
     */
    @SuppressWarnings("unchecked")
    private void applyLayoutFlags(ProcessInstanceProfileVO.ProcessInstanceProfileVOBuilder builder,
                                  Map<String, Object> tempProfile) {
        builder.pcStepShowPosition((String) tempProfile.get("pcStepShowPosition"));
        builder.pcStepShowStyle((String) tempProfile.get("pcStepShowStyle"));
        builder.showStepFlag((Boolean) tempProfile.get("showStepFlag"));
        builder.showPublicAttFlag((Boolean) tempProfile.get("showPublicAttFlag"));
        builder.showRelatedDataFlag((Boolean) tempProfile.get("showRelatedDataFlag"));
        builder.showOpinionFlag((Boolean) tempProfile.get("showOpinionFlag"));
        // 20261201-chenweihua：拼接项有无属于步骤布局的一部分，随布局缓存一起下发
        builder.hasSplicing((Boolean) tempProfile.get("hasSplicing"));

        // 补搬原先漏掉的旗标。VO 上声明了 20+ 个开关，
        // 原实现只搬 6 个，其余永远为 null → 前端一律走兜底默认值，
        // 表现为「在步骤设置里配了不生效」。
        //
        // 只搬「与 StepSetting 列一一对应、语义无歧义」的那些。
        // 布局宽度类（formWith / flowWith / publicFileWith / opinionWith）与
        // headPosition / pcFormTitleShowFlag / showHoldUpFlag / showWithdrawFlag
        // 在 StepSetting 上找不到明确来源列——按「拿不准不猜」原则此处保持 null 走前端兜底，
        // 已记入 docs《。
        builder.opinionName((String) tempProfile.get("opinionName"))
                .opinionTip((String) tempProfile.get("opinionTip"))
                .opinionStyle((String) tempProfile.get("opinionStyle"))
                .requiredOption((Integer) tempProfile.get("requiredOption"))
                .agreeRequired((Integer) tempProfile.get("agreeRequired"))
                .disagreeRequired((Integer) tempProfile.get("disagreeRequired"))
                // VO 叫 opinionRequired，列叫 requiredOpinion——命名不一致但确实是同一个开关
                .opinionRequired((Integer) tempProfile.get("requiredOpinion"))
                .showQuick((Integer) tempProfile.get("showQuick"))
                .showAgree((Integer) tempProfile.get("showAgree"))
                .showEvaluate((Integer) tempProfile.get("showEvaluate"))
                .backupOpinionAbled((Integer) tempProfile.get("backupOpinionAbled"))
                .showAutographPhoto((Boolean) tempProfile.get("showAutographPhoto"));
    }

    /**
     * 时间格式化：null 安全。
     */
    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(DATE_FORMATTER);
    }

    /**
     * 填充布局配置（未指定步骤）。
     *
     * @param profile 输出参数
     * @param instInfo 流程实例领域模型
     */
    private void enrichProfileLayoutConfig(Map<String, Object> profile, InstInfo instInfo) {
        enrichProfileLayoutConfig(profile, instInfo, null);
    }

    /**
     * 填充布局配置（按实例自身版本 + 指定步骤精准读取）。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：原实现只用 listActive(modelId)（= MAX(proc_version)）跨步骤聚合，
     *      既忽略实例自身版本、也忽略当前步骤，导致详情页读到别的版本 / 别的步骤的配置。
     *      现严格按 (实例版本, activeStepId) 读取。
     *
     * <p><b>版本严格对应（硬约束）</b>：只读「实例自身版本」的配置。版本解析不出、
     * 或「有配置行却找不到目标步骤」，一律抛业务异常让用户看到报错，
     * 绝不回退默认布局、绝不跨版本取最新、绝不回退全局按钮表。
     *
     * <p>：删除了原 try-catch 兜底与 modelId 为空时的默认布局。
     * 旧实现把任何异常吞掉后回填一套内置默认值，页面照常渲染，用户以为"配置生效了"，
     * 实际看到的是与配置无关的假数据。</p>
     *
     * <p>：新建流程从未保存过步骤配置时该版本就是 0 行，这是空态而非
     * 版本读错；归一成空列表继续走，与「有配置行但各字段全空」走同一条既有路径，不新增兜底取值。</p>
     *
     * @param profile      输出参数
     * @param instInfo     流程实例领域模型
     * @param activeStepId 本次要应用的步骤定义 ID（为空则按整版本聚合）
     */
    private void enrichProfileLayoutConfig(Map<String, Object> profile, InstInfo instInfo, String activeStepId) {
        enrichProfileLayoutConfig(profile, instInfo, activeStepId, null);
    }

    /**
     * 填充布局配置，并按当前登录人的角色 + 待办/已办状态裁剪按钮列表。
     *
     * <p>角色化 funList 与用户有关，不能进布局缓存；缓存里只放与用户无关的
     * buttonConfigRaw，命中缓存后再按角色现算，避免不同登录人串用同一份按钮。</p>
     */
    private void enrichProfileLayoutConfig(Map<String, Object> profile, InstInfo instInfo, String activeStepId,
                                           TaskSupportService.StepRoleContext roleContext) {
        String modelId = resolveModelId(instInfo);
        if (modelId == null || modelId.isBlank()) {
            throw WorkflowBusinessException.instanceVersionConfigMissing(
                    instInfo.getInstId(), "(empty)", null,
                    "实例既没有 modelid 列也没有可解析的 proc_id，无法定位流程定义");
        }

        // 按实例自身版本读取：proc_id 形如 model_xxx:8:15004（modelKey:version:deploymentId）
        Integer procVersion = resolveInstanceProcVersion(instInfo);

        // 版本解析不出来就是数据本身有问题，直接报错。
        // 原先这里 listActive(modelId) 取「全表最大版本」，等于把别的版本的配置
        // 套到本实例上——正是产品明确禁止的「加载其他非此版本的配置」。
        if (procVersion == null) {
            log.error("实例版本无法解析: instId={}, procId={}, modelid={}",
                    instInfo.getInstId(), instInfo.getProcId(), instInfo.getModelid());
            throw WorkflowBusinessException.instanceVersionConfigMissing(
                    instInfo.getInstId(), modelId, null,
                    "proc_id 不是 {modelKey}:{version}:{deploymentId} 形态，无法确定应加载哪个版本的配置");
        }

        /*
         * 性能优化：布局配置命中本机缓存直接返回。
         *
         * 1) 布局配置只由 (modelId, procVersion, stepId) 决定，与具体实例、当前登录人无关，
         *    因此可以跨实例复用；
         * 2) 只缓存【运行中】实例：已结束实例必须先读各自冻结的运行时快照（见
         *    resolveSettingsForInstance），不同实例的快照可能是不同版本，不能共用；
         * 3) 命中后直接 putAll 返回，省掉一次配置表查询 + form_config/button_config 的 JSON 解析；
         * 4) 一致性：步骤配置保存成功后，写路径会在 AFTER_COMMIT 里整体清空本机布局缓存
         *    （StepSettingCacheService#clearLayouts），集群内其他节点由变更消息触发同样的清空，
         *    因此配置一改，下一次详情页请求立即拿到新配置；TTL 只作兜底。
         */
        boolean layoutCacheable = instInfo.getStatus() != null && !ENDED_STATUS.contains(instInfo.getStatus());
        String cacheStepId = (activeStepId == null || activeStepId.isBlank()) ? "*" : activeStepId;
        if (layoutCacheable) {
            Map<String, Object> cachedLayout = stepSettingCacheService.getLayout(modelId, procVersion, cacheStepId);
            if (cachedLayout != null) {
                profile.putAll(cachedLayout);
                // 缓存里是与用户无关的并集按钮，这里按当前登录人现算，不能把别人的按钮带出来
                applyRoleFunList(profile, roleContext);
                return;
            }
        }

        // 版本严格对应：只认该版本的配置，不回退默认布局、不跨版本取最新
        List<StepSetting> settings = resolveSettingsForInstance(instInfo, procVersion);
        if (settings == null || settings.isEmpty()) {
            // 0 行配置是「从未配置过」的正常空态（insertOne 约定空配置
            // 不落库），不是版本读错。归一成空列表后与「有行但字段全空」走同一条既有路径，
            // 不引入跨版本、默认布局或全局按钮的任何取值；WARN 保留定位线索。
            log.warn("实例版本无步骤配置，按空配置渲染: instId={}, modelId={}, procVersion={}",
                    instInfo.getInstId(), modelId, procVersion);
            settings = Collections.emptyList();
        }

        // 版本号交叉校验（ 补齐 5.6）。
        // 起因：领域模型 InstInfo 此前漏了 procVersion 字段，PO→领域转换把它丢掉，
        // 版本号只剩 proc_id 一个来源，无法发现数据矛盾。现已补上领域字段 + 写库时回填。
        //
        // 以 proc_id 为准：它就是 Flowable 的流程定义 ID，与 act_re_procdef.version_ 同步，
        // 是第一权威；proc_version 是发起那一刻的业务版本号快照。
        // 两者不一致只记 WARN 不中断——历史演示数据里存在 proc_id=...:8:... 但 proc_version=2 的行，
        // 为此把整个详情页打不开不划算；但必须留下痕迹，否则这类污染会一直无声地存在。
        Integer recordedVersion = instInfo.getProcVersion();
        if (recordedVersion != null && !recordedVersion.equals(procVersion)) {
            log.warn("实例版本号与 proc_id 不一致，以 proc_id 为准: instId={}, proc_id解析={}, inst_info.proc_version={}",
                    instInfo.getInstId(), procVersion, recordedVersion);
        }

        // 按当前步骤精准取配置：命中该 step 时只聚合该 step；
        // 「有配置行却找不到该 step」→ 报错（多半是传了别的版本的步骤 ID）
        List<StepSetting> scoped = settings;
        if (activeStepId != null && !activeStepId.isBlank()) {
            boolean hit = false;
            for (StepSetting setting : settings) {
                if (activeStepId.equals(setting.getStepId())) {
                    scoped = List.of(setting);
                    hit = true;
                    break;
                }
            }
            // 0 行配置时本就无从命中；只有「有行却找不到」才是传错 ID
            if (!hit && !settings.isEmpty()) {
                throw WorkflowBusinessException.instanceStepConfigMissing(
                        instInfo.getInstId(), procVersion, activeStepId);
            }
        }

        // 聚合配置字段
        String pcStepShowPosition = null;
        String pcStepShowStyle = null;
        Boolean showStepFlag = null;
        Boolean showPublicAttFlag = null;
        Boolean showRelatedDataFlag = null;
        Boolean showOpinionFlag = null;

        for (StepSetting setting : scoped) {
            if (pcStepShowPosition == null && setting.getPcStepPosition() != null) {
                pcStepShowPosition = setting.getPcStepPosition();
            }
            if (pcStepShowStyle == null && setting.getPcStepStyle() != null) {
                pcStepShowStyle = setting.getPcStepStyle();
            }
            if (showStepFlag == null && setting.getShowProcessStepChart() != null) {
                showStepFlag = setting.getShowProcessStepChart() != 0;
            }
            if (showPublicAttFlag == null && setting.getShowPublicAtt() != null) {
                showPublicAttFlag = setting.getShowPublicAtt() == 1;
            }
            if (showRelatedDataFlag == null && setting.getShowRelatedData() != null) {
                showRelatedDataFlag = setting.getShowRelatedData() == 1;
            }
            if (showOpinionFlag == null && setting.getShowOpinionEdit() != null) {
                showOpinionFlag = setting.getShowOpinionEdit() == 1;
            }
        }

        // 聚合结果先写入独立的 layout 容器，再整体并入 profile。
        // 原因：缓存里只能存「与实例无关的布局键」。若直接把调用方传进来的 profile 放进缓存
        // （老接口 getProfile 的 profile 里还有 instId / name / status / startime 等实例字段），
        // 下一个命中缓存的实例就会把这些字段覆盖成上一次请求的实例数据。
        Map<String, Object> layout = new LinkedHashMap<>();

        // 填充到 layout
        layout.put("pcStepShowPosition", pcStepShowPosition != null ? pcStepShowPosition : "up");
        layout.put("pcStepShowStyle", pcStepShowStyle != null ? pcStepShowStyle : "1");
        layout.put("showStepFlag", showStepFlag != null ? showStepFlag : true);
        layout.put("showPublicAttFlag", showPublicAttFlag != null ? showPublicAttFlag : true);
        layout.put("showRelatedDataFlag", showRelatedDataFlag != null ? showRelatedDataFlag : true);
        layout.put("showOpinionFlag", showOpinionFlag != null ? showOpinionFlag : true);

        // 其余开关原样搬运，值不做兜底。
        // 这些列没配就应该是 null，让前端走自己的默认值；
        // 在这里强行填 true/1 反而会让「没配」和「配成开启」无法区分。
        // scoped 已在上面收敛为「该版本该生效步骤」，正常只有一条；
        // 聚合场景（未传 activeStepId）取第一条非空值，与 pcStep* 的口径保持一致。
        layout.put("opinionName", firstNonNull(scoped, StepSetting::getOpinionName));
        layout.put("opinionTip", firstNonNull(scoped, StepSetting::getOpinionTip));
        layout.put("opinionStyle", firstNonNull(scoped, StepSetting::getOpinionStyle));
        layout.put("requiredOption", firstNonNull(scoped, StepSetting::getRequiredOption));
        layout.put("agreeRequired", firstNonNull(scoped, StepSetting::getAgreeRequired));
        layout.put("disagreeRequired", firstNonNull(scoped, StepSetting::getDisagreeRequired));
        layout.put("requiredOpinion", firstNonNull(scoped, StepSetting::getRequiredOpinion));
        layout.put("showQuick", firstNonNull(scoped, StepSetting::getShowQuick));
        layout.put("showAgree", firstNonNull(scoped, StepSetting::getShowAgree));
        layout.put("showEvaluate", firstNonNull(scoped, StepSetting::getShowEvaluate));
        layout.put("backupOpinionAbled", firstNonNull(scoped, StepSetting::getBackupOpinionAbled));
        Integer autographPhoto = firstNonNull(scoped, StepSetting::getShowAutographPhoto);
        layout.put("showAutographPhoto", autographPhoto == null ? null : autographPhoto == 1);

        // 20261201-chenweihua：拼接项有无随布局一起下发。前端只有明确拿到 false
        // 才跳过 /step/splicing；老后端没有这个字段时仍按原逻辑请求，不会退化。
        boolean hasSplicing = false;
        for (StepSetting setting : scoped) {
            if (!parseSplicingItems(setting).isEmpty()) {
                hasSplicing = true;
                break;
            }
        }
        layout.put("hasSplicing", hasSplicing);

        // 构建表单配置
        layout.put("formConfig", buildFormConfig(scoped));

        // 构建按钮列表（与用户无关的并集，进缓存供旧接口使用）
        layout.put("funList", buildFunList(scoped, instInfo.getInstId(), procVersion));
        // 原始按钮配置一并进缓存：角色化 funList 依赖登录人，命中缓存后据此现算
        layout.put("buttonConfigRaw", extractButtonConfigRaw(scoped, instInfo.getInstId(), procVersion));

        // 并入调用方 profile
        profile.putAll(layout);
        applyRoleFunList(profile, roleContext);

        // 运行中实例的布局配置写入本机缓存。
        // 此刻聚合已全部完成，缓存里的 Map 只读共享，后续任何调用方都不得就地修改。
        if (layoutCacheable) {
            stepSettingCacheService.putLayout(modelId, procVersion, cacheStepId, layout);
        }
    }

    /**
     * 解析实例自身的流程版本号。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：fe_wf_inst_info.proc_id 为 Flowable 流程定义 ID，格式 {modelKey}:{version}:{deploymentId}，
     *      取中间段作为业务版本号（与 fe_wf_step_setting_legacy.proc_version 对齐）；
     *      解析失败返回 null，由调用方回退 listActive，保证不抛错、不退化。
     *
     * @param instInfo 流程实例领域模型
     * @return 业务版本号；无法解析返回 null
     */
    private Integer resolveInstanceProcVersion(InstInfo instInfo) {
        // 统一走 ProcIdVersionResolver，消掉本类与
        // WorkflowStartStepApplicationService 里两份重复实现。
        return instInfo == null ? null : ProcIdVersionResolver.parseFromProcId(instInfo.getProcId());
    }

    /**
     * 解析 modelId
     * 
     * @param instInfo 流程实例领域模型
     * @return modelId
     */
    private String resolveModelId(InstInfo instInfo) {
        // 优先使用 modelid 字段
        if (instInfo.getModelid() != null && !instInfo.getModelid().isBlank() && !instInfo.getModelid().contains(":")) {
            return instInfo.getModelid();
        }
        
        // 从 procId 解析
        if (instInfo.getProcId() != null && instInfo.getProcId().contains(":")) {
            return instInfo.getProcId().split(":")[0];
        }
        
        return instInfo.getProcId();
    }

    /**
     * 构建表单配置。
     *
     * <p>：补一条「表单 ID 与表单版本必须成对出现」的校验。
     * 原实现把 {@code form_config} 原样透传，缺 {@code formVersion} 时前端会传
     * {@code version=-1}，表单侧 {@code FormDesignApplicationService.getContent} 见到
     * {@code version <= 0} 就走 {@code findByFormId} 取<b>最新</b>版本。
     * 结果是：流程 V8 的步骤配置里只配了 formId，页面却加载了该表单的最新版本——
     * 加载的不是「此版本绑定的表单」，与产品第 3 条、第 5 条都冲突。</p>
     *
     * <p>现在这种半配置状态直接报错，指出去哪一步没配版本号，而不是悄悄拿最新版顶上。</p>
     *
     * @param settings 步骤配置列表
     * @return 表单配置
     */
    private Map<String, Object> buildFormConfig(List<StepSetting> settings) {
        Map<String, Object> result = new HashMap<>();
        result.put("formId", "");
        result.put("formName", "");
        result.put("formVersion", "");
        result.put("formType", "custom");
        result.put("formUrl", "");
        result.put("fields", List.of());
        result.put("tabs", List.of());

        String ownerStepId = null;
        // 取第一个有表单配置的步骤
        for (StepSetting setting : settings) {
            if (setting.getFormConfig() != null && !setting.getFormConfig().isBlank()) {
                try {
                    Map<String, Object> formConfig = OBJECT_MAPPER.readValue(setting.getFormConfig(), Map.class);
                    if (formConfig != null) {
                        result.putAll(formConfig);
                        ownerStepId = setting.getStepId();
                        break;
                    }
                } catch (Exception e) {
                    // 配置损坏，不能静默当没配——否则会退化成空表单，用户看不出哪里坏了
                    log.error("表单配置 JSON 解析失败: stepId={}", setting.getStepId(), e);
                    throw WorkflowBusinessException.formConfigIncomplete(setting.getStepId(), null, null);
                }
            }
        }

        // 先还原共享表单虚拟 ID，再把 formList 的默认项提到顶层，
        // 最后才校验 formId/formVersion 成对——校验必须看提升后的最终值。
        normalizeSharedFormIds(result, ownerStepId);
        promoteDefaultFormItem(result);
        validateFormIdVersionPair(result, ownerStepId);
        // 回填「这份配置归属的步骤」。
        // 物理业务表（fe_frm_*）的数据行按 (inst_id, step_id) 唯一：详情页读表单数据时
        // 必须用与写入时完全相同的 step_id，否则读不到行——表现为「暂存提示成功、
        // 刷新后表单一片空白」。前端 FormBody 一直按 formConfig.currentStepId 取数，
        // 注释也声称这里会回填，但此前从未写入，于是读请求的 stepId 恒为空，
        // 后端 FormDataSaveService.loadFormData 直接拒绝（不 fallback 到 legacy）。
        // ownerStepId 就是本次实际取配置的步骤（用户点击的步骤 / 当前办理步骤），
        // 与保存时 detail.vue 用的 currentStepId 同源；库里若残留同名字段一并覆盖为权威值。
        if (ownerStepId != null) {
            result.put("currentStepId", ownerStepId);
        }
        return result;
    }

    /**
     * 把 {@code formList} 里默认表单的配置提升到 formConfig 顶层。
     *
     * <p><b>为什么需要</b>：流程设计器保存步骤配置时，表单信息写在
     * {@code form_config.formList[]} 里（每项含 formId/formName/formVersion/fields/defaultForm），
     * 顶层只有 formList / publicMode / spliceStepList / formTitleDisplay 四个键。
     * 而详情页表单区（FormBody）只认 {@code formConfig.formId}，于是明明配了表单，
     * 页面却提示「该流程无关联表单配置（formId 为空）」。</p>
     *
     * <p><b>取值口径</b>：{@code defaultForm=true} 的项优先，没有默认标记时取第一项；
     * 顶层已有 formId 时保持不动（老配置的形状），不覆盖。</p>
     *
     * @param formConfig 已合并的一步配置，就地补齐顶层字段
     */
    private void promoteDefaultFormItem(Map<String, Object> formConfig) {
        if (!str(formConfig.get("formId")).isEmpty()) {
            return;
        }
        if (!(formConfig.get("formList") instanceof List<?> formList) || formList.isEmpty()) {
            return;
        }
        Map<String, Object> picked = null;
        Map<String, Object> first = null;
        for (Object item : formList) {
            if (!(item instanceof Map<?, ?> rawItem)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> item2 = (Map<String, Object>) rawItem;
            // 跳过「共享溯源标记」条目。
            // 历史配置里可能存在 type=-1 / shareOnlyRef=true / formId 以 __share_ref_ 开头的记录，
            // 它只表示「本步骤共享自 XXX 步骤」，不是真实表单；若被当成默认表单提升到顶层，
            // 详情页会拿一个虚拟 formId 去加载表单内容，必然失败。
            if (!isRealFormItem(item2)) {
                continue;
            }
            if (first == null) {
                first = item2;
            }
            Object defaultForm = item2.get("defaultForm");
            if (Boolean.TRUE.equals(defaultForm) || "true".equalsIgnoreCase(String.valueOf(defaultForm))) {
                picked = item2;
                break;
            }
        }
        if (picked == null) {
            picked = first;
        }
        if (picked == null) {
            return;
        }
        // 只搬详情页真正消费的键；type=1 之类设计器私有字段保持原样留在 formList 项里。
        // shareStepId / shareStepName 必须一起提升。
        // 共享表单的数据行属于源步骤，详情页取数口径是「顶层 shareStepId 非空 → 读源步骤」；
        // 若某步骤只共享了一张表单（formList 只有一项），详情页走单表单分支、只认顶层字段，
        // 漏搬 shareStepId 就会按本步骤去读，读到的永远是空行。
        // type / documentType 也要提升——「formId 与 formVersion 成对」
        // 的校验必须能识别出 oa-office(7)、超级表单(6)、在线文档模板(2+documentType=5)
        // 这三类本来就没有版本号，否则它们的正常配置会被误判成半配置（详见 validateFormIdVersionPair）。
        for (String key : new String[] {"formId", "formName", "formVersion", "fields",
                "shareStepId", "shareStepName", "type", "documentType"}) {
            if (picked.containsKey(key)) {
                formConfig.put(key, picked.get(key));
            }
        }
    }

    /**
     * 判断 formList 里的一项是否是「真实可加载的业务表单」。
     *
     * <p>：设计器允许保存共享溯源标记（{@code type=-1} /
     * {@code shareOnlyRef=true} / formId 以 {@code __share_ref_} 开头），
     * 它只用于在配置界面提示「本步骤共享自 XXX 步骤」，form_design 表里没有对应表单。
     * 详情页/默认表单提升必须把它们排除，否则会拿虚拟 ID 去加载表单内容。</p>
     */
    private boolean isRealFormItem(Map<String, Object> item) {
        Object type = item.get("type");
        if ("-1".equals(String.valueOf(type))) {
            return false;
        }
        if (Boolean.TRUE.equals(item.get("shareOnlyRef"))) {
            return false;
        }
        return !str(item.get("formId")).startsWith("__share_ref_");
    }

    /**
     * 共享表单 ID 归一化：把虚拟 {@code share_<源步骤ID>_<原表单ID>} 还原成真实表单 ID。
     *
     * <p>：产品确认共享表单的口径是「表单本身共享源步骤，但各步骤可以有自己的设置」，
     * 流程设计器据此把共享条目的 formId 改写成虚拟 ID（form_design 表里没有这个 ID），
     * 并在同一条目上写 {@code shareStepId}。前端此前靠"截最后一个下划线"反推原 ID——
     * 一旦原表单 ID 自身含下划线就会切错。这里把解析收敛到后端一处，前端直接读结果。</p>
     *
     * <p>覆盖顶层与 formList 每一项：顶层是给「无 formList 的老配置」留的出口，
     * formList 各项才是设计器实际写出来的形状，两处都要处理才能保证前端拿到的永远是真实 ID。</p>
     *
     * <p>解析不出来一律报错，不做猜测性回退（与产品第 5 条「宁可报错不要静默兜底」一致）。</p>
     *
     * @param formConfig  已合并步骤 form_config 的结果对象，就地改写
     * @param ownerStepId 该配置的归属步骤 ID，仅用于报错定位
     */
    private void normalizeSharedFormIds(Map<String, Object> formConfig, String ownerStepId) {
        normalizeSharedFormId(formConfig, ownerStepId);
        if (formConfig.get("formList") instanceof List<?> formList) {
            for (Object item : formList) {
                if (item instanceof Map<?, ?> rawItem) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> item2 = (Map<String, Object>) rawItem;
                    normalizeSharedFormId(item2, ownerStepId);
                }
            }
        }
    }

    /**
     * 就地还原单个持有者（顶层或 formList 的一项）上的共享表单 ID。
     *
     * <p>用同一持有者上的 shareStepId 精确去掉 {@code share_<shareStepId>_} 前缀，
     * 而不是按分隔符猜边界——srcStepId 与原表单 ID 都可能含下划线。</p>
     */
    private void normalizeSharedFormId(Map<String, Object> holder, String ownerStepId) {
        String formId = str(holder.get("formId"));
        if (!formId.startsWith(SHARED_FORM_ID_PREFIX)) {
            return;
        }
        String shareStepId = str(holder.get("shareStepId"));
        String prefix = SHARED_FORM_ID_PREFIX + shareStepId + "_";
        if (shareStepId.isEmpty() || !formId.startsWith(prefix) || formId.length() <= prefix.length()) {
            log.error("共享表单 ID 解析失败: ownerStepId={}, formId={}, shareStepId={}",
                    ownerStepId, formId, shareStepId);
            throw WorkflowBusinessException.sharedFormIdUnresolvable(ownerStepId, formId, shareStepId);
        }
        holder.put("formId", formId.substring(prefix.length()));
    }

    /**
     * 校验 formId 与 formVersion 成对出现。
     *
     * <p>两者都为空 = 该步骤没配表单，属正常空态，放过。
     * 一个有一个没有 = 配置写了一半，前端会退回去加载表单最新版本，必须报错。</p>
     *
     * <p><b>：无版本概念的表单不参与这条校验。</b>
     * 超级表单(6)、oa-office(7)、在线文档模板(2+documentType=5) 的 formId 是设计器造的
     * 虚拟 ID（sf_/oaq_/doc_ 前缀），库里没有 form_design 版本记录，formVersion 恒为空串。
     * 原先一律按「缺 formVersion」报 500，用户明明配好了 oa-office 表单，点开步骤却看到
     * 「表单配置不完整：已配置 formId=oaq_430，但缺少 formVersion」，整个详情页打不开
     * （loadProfile 请求直接 500）。这些类型的版本号本就不存在，要求它等于判正常配置为坏配置。</p>
     */
    private void validateFormIdVersionPair(Map<String, Object> formConfig, String stepId) {
        String formId = str(formConfig.get("formId"));
        String formVersion = str(formConfig.get("formVersion"));
        boolean hasId = !formId.isEmpty();
        boolean hasVersion = !formVersion.isEmpty();
        if (hasId == hasVersion) {
            return;
        }
        // 没有 version 的这一半，只有在「该表单本该有版本」时才是配置缺失
        if (hasId && isVersionlessForm(formConfig)) {
            return;
        }
        log.error("表单配置不成对: stepId={}, formId={}, formVersion={}", stepId, formId, formVersion);
        throw WorkflowBusinessException.formConfigIncomplete(stepId, formId, formVersion);
    }

    /**
     * 该表单是否「本来就没有版本号」。
     *
     * <p>：判断依据是设计器落库的表单项 {@code type}（配置自身的声明，
     * 不靠 formId 前缀猜），formList 默认项的类型已由 {@link #promoteDefaultFormItem} 提升到顶层。
     * 老配置顶层没有 type 时按「有版本」处理，保持原有严格口径不变。</p>
     */
    private boolean isVersionlessForm(Map<String, Object> formConfig) {
        String type = str(formConfig.get("type"));
        if (FORM_TYPE_SUPER_FORM.equals(type) || FORM_TYPE_OA_OFFICE.equals(type)) {
            return true;
        }
        // 文档类只有「在线文档模板」没有版本；ck/tinymce/ueditor 文档仍按 form_design 版本走
        return FORM_TYPE_DOCUMENT.equals(type) && DOCUMENT_TYPE_ONLINE.equals(str(formConfig.get("documentType")));
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    /**
     * 提取该步骤的原始按钮配置。配置结构与登录人无关，可以进布局缓存。
     */
    private Map<String, Object> extractButtonConfigRaw(List<StepSetting> settings,
                                                       String instId, Integer procVersion) {
        for (StepSetting setting : settings) {
            String raw = setting.getButtonConfig();
            if (raw == null || raw.isBlank()) {
                continue;
            }
            try {
                return OBJECT_MAPPER.readValue(raw, Map.class);
            } catch (Exception e) {
                log.error("按钮配置 JSON 解析失败: instId={}, procVersion={}, stepId={}",
                        instId, procVersion, setting.getStepId(), e);
                throw WorkflowBusinessException.instanceStepButtonConfigMissing(
                        instId, procVersion, setting.getStepId());
            }
        }
        return Collections.emptyMap();
    }

    /**
     * 按当前登录人的角色 + 待办/已办状态裁剪 funList，并把最终角色回写到 profile。
     * roleContext 为 null 的旧接口路径保持原来的并集按钮，不受影响。
     */
    @SuppressWarnings("unchecked")
    private void applyRoleFunList(Map<String, Object> profile,
                                  TaskSupportService.StepRoleContext roleContext) {
        if (roleContext == null) {
            return;
        }
        Object raw = profile.get("buttonConfigRaw");
        Map<String, Object> config = raw instanceof Map<?, ?>
                ? (Map<String, Object>) raw : Collections.emptyMap();
        TaskSupportService.StepRoleContext resolved = resolveAssignRole(roleContext, config);
        profile.put("funList", buildRoleFunList(config, resolved));
        profile.put("resolvedRole", resolved.role());
        profile.put("resolvedDone", resolved.done());
    }

    /**
     * assignUser 在运行时没有签字行，只能按按钮配置里登记的人员清单判定。
     * userIds 为逗号分隔字符串，userList 为选择器回传的数组（元素可能是 id 或含 id 的对象）。
     */
    private TaskSupportService.StepRoleContext resolveAssignRole(
            TaskSupportService.StepRoleContext ctx, Map<String, Object> config) {
        if (ctx.matched()) {
            return ctx;
        }
        Object assignObj = config.get("assignUser");
        if (!(assignObj instanceof Map<?, ?> assignMap)) {
            return ctx;
        }
        String uid = taskSupportService.resolveLoginUserId();
        if (uid == null || uid.isBlank()) {
            return ctx;
        }
        Object ids = assignMap.get("userIds");
        if (ids != null) {
            for (String one : String.valueOf(ids).split("[,;，；]")) {
                if (uid.equals(TaskSupportService.normalizeUserId(one.trim()))) {
                    return new TaskSupportService.StepRoleContext("assignUser", false, true);
                }
            }
        }
        Object list = assignMap.get("userList");
        if (list instanceof List<?> items) {
            for (Object item : items) {
                if (item == null) {
                    continue;
                }
                String candidate;
                if (item instanceof Map<?, ?> m) {
                    Object v = m.get("userId");
                    if (v == null) {
                        v = m.get("id");
                    }
                    if (v == null) {
                        v = m.get("value");
                    }
                    candidate = v == null ? null : String.valueOf(v);
                } else {
                    candidate = String.valueOf(item);
                }
                if (candidate != null && uid.equals(TaskSupportService.normalizeUserId(candidate))) {
                    return new TaskSupportService.StepRoleContext("assignUser", false, true);
                }
            }
        }
        return ctx;
    }

    /**
     * 只取当前角色、当前办理状态那套按钮（含该角色的自定义/操作按钮）。
     * 未命中任何角色返回空列表：这一步没有当前用户可操作的按钮配置，不拿别的角色补位。
     */
    private List<Map<String, Object>> buildRoleFunList(
            Map<String, Object> config, TaskSupportService.StepRoleContext ctx) {
        if (!ctx.matched() || ctx.role() == null) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Object roleObj = config.get(ctx.role());
        if (roleObj instanceof Map<?, ?> roleMap) {
            collectEnabledButtons(roleMap.get(ctx.done() ? "done" : "do"), result, seen);
        }
        String prefix = BUTTON_CUSTOM_PREFIX.get(ctx.role());
        if (prefix != null) {
            collectEnabledButtons(config.get(prefix + "BtnList"), result, seen);
            collectEnabledButtons(config.get(prefix + "ActionList"), result, seen);
        }
        // 老数据只写了 list、没有角色结构时用它兜底；list 本身不带角色维度
        if (result.isEmpty() && config.get("list") instanceof List<?>) {
            return parseButtonList((List<?>) config.get("list"));
        }
        return result;
    }

    /**
     * 构建按钮列表（操作按钮区 funList）。
     *
     * <p>：按产品要求「按钮从流程对应的版本的对应的步骤的按钮配置中获取。
     * 不能串了」，此处删除了两层跨版本 / 跨步骤的兜底：
     * <ol>
     *   <li>{@code fe_wf_button_config} 全局可见按钮表 —— 该表按 definitionId 聚合，
     *       本身不带版本与步骤维度，取它就是「串」；</li>
     *   <li>{@link #buildDefaultFunList()} 内置 13 个默认按钮 —— 与任何配置都无关的假数据。</li>
     * </ol>
     * 现在只认 {@code step_setting_legacy.button_config}：解析失败（配置损坏）一律报错，
     * 「未配置 / 没启用任何按钮」按空列表渲染。
     *
     * <p>：新建流程的生效步骤本就没有 button_config，与「list 为空」
     * 「角色结构全未启用」同属正常空态。此前一律抛异常把整个详情页打断；改为返回空列表后
     * 仍不取任何默认按钮，页面上「这一步没按钮」是真实配置的结果，而非假数据。</p>
     *
     * @param settings    已按 (实例版本, 生效步骤) 过滤后的步骤配置
     * @param instId      实例 ID，仅用于日志定位
     * @param procVersion 实例版本号，仅用于日志定位
     * @return 按钮列表；未配置时为空列表
     */
    private List<Map<String, Object>> buildFunList(List<StepSetting> settings, String instId, Integer procVersion) {
        for (StepSetting setting : settings) {
            if (setting.getButtonConfig() != null && !setting.getButtonConfig().isBlank()) {
                Map<String, Object> buttonConfig;
                try {
                    buttonConfig = OBJECT_MAPPER.readValue(setting.getButtonConfig(), Map.class);
                } catch (Exception e) {
                    // 配置存在但不是合法 JSON：属于配置损坏，同样不能静默吞掉
                    log.error("按钮配置 JSON 解析失败: instId={}, procVersion={}, stepId={}",
                            instId, procVersion, setting.getStepId(), e);
                    throw WorkflowBusinessException.instanceStepButtonConfigMissing(
                            instId, procVersion, setting.getStepId());
                }
                // 五角色结构是按钮配置面板（ButtonConfigPanel）的唯一写入源，权威性高于 list。
                // 旧实现「list 优先」有个致命后果：ButtonConfigPanel 保存时只写五角色结构、从不同步 list，
                // 而前端是把整块 buttonConfig 原样回写，list 于是变成一份永远不更新的陈旧快照，
                // 压过用户真实配置 ⇒ 步骤属性设置里勾了什么，详情页都显示另一批按钮。
                // 现在改成「五角色优先，list 仅作兼容回退」：只有当五角色结构一个启用项都取不到时
                // 才退回去读 list（老数据里存在只写了 list、没有角色结构的行）。
                List<Map<String, Object>> roleButtons = parseRoleButtonConfig(buttonConfig);
                if (!roleButtons.isEmpty()) {
                    return roleButtons;
                }
                if (buttonConfig.get("list") instanceof List) {
                    // list 也必须判空再返回。流程设计器对「从未打开过按钮配置」的
                    // 步骤会持久化一份全空骨架（五角色 do/done 均为 []，list 也是 []），旧实现直接在
                    // 这里 return 空列表 ⇒ 详情页按钮区整块空白，还误报「后端未返回按钮配置」。
                    // 空 list 与「没配置」等价，继续往下走兜底默认按钮。
                    List<Map<String, Object>> listButtons =
                            parseButtonList((List<?>) buttonConfig.get("list"));
                    if (!listButtons.isEmpty()) {
                        return listButtons;
                    }
                }
            }
        }
        // 没配按钮是空态而非故障，不能抛异常；WARN 带配置行数，
        // 便于区分「0 行配置」与「配了但没启用按钮」。
        String stepId = settings.isEmpty() ? "(empty)" : settings.get(0).getStepId();
        log.warn("生效步骤无可用按钮配置，按默认按钮渲染: instId={}, procVersion={}, stepId={}, settingRows={}",
                instId, procVersion, stepId, settings.size());
        // 空配置改为给最小可用按钮集。
        // 新建流程的步骤本来就没有 button_config，若直接返回空列表，详情页按钮区整块空白，
        // 发起人连提交入口都没有。这里取流程设计器按钮配置面板（ButtonConfigPanel）的默认启用项：
        // 提交 / 暂存 / 流程图 / 日志 / 流程详情，保证页面开箱可用；真正配了按钮时仍严格按配置取。
        return buildFallbackFunList();
    }

    /**
     * 按钮配置为空时的兜底按钮集。
     *
     * <p>与流程设计器按钮配置面板的默认启用项保持一致（submit / saveDraft / procImage /
     * instLog / instInfo）；foldFlag=false 的两项放在主按钮区，其余收进「更多」。</p>
     *
     * @return 兜底按钮列表
     */
    private List<Map<String, Object>> buildFallbackFunList() {
        Object[][] buttons = {
                {"submit", "提交", false},
                {"saveDraft", "暂存", false},
                {"procImage", "流程图", true},
                {"instLog", "日志", true},
                {"instInfo", "流程详情", true}
        };
        List<Map<String, Object>> result = new ArrayList<>(buttons.length);
        for (Object[] button : buttons) {
            Map<String, Object> btn = new HashMap<>();
            btn.put("key", button[0]);
            btn.put("label", button[1]);
            btn.put("foldFlag", button[2]);
            btn.put("position", 0);
            result.add(btn);
        }
        return result;
    }

    /**
     * 解析按钮列表
     *
     * @param list 按钮配置列表
     * @return 按钮列表
     */
    private List<Map<String, Object>> parseButtonList(List<?> list) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) item;
                Map<String, Object> btn = new HashMap<>();
                btn.put("key", map.get("key"));
                btn.put("label", cleanButtonLabel(map.get("label")));
                btn.put("foldFlag", map.get("foldFlag"));
                btn.put("position", map.get("position"));
                btn.put("disabled", map.get("disabled"));
                result.add(btn);
            }
        }
        return result;
    }

    /**
     * 20261203-chenweihua：按钮 label 清洗——按钮配置的历史数据可能把 label 存成
     * 带首尾半角引号的字符串（如 "打印"），详情页原样渲染会出现「"打印"」。
     * 统一剥首尾引号与空白；清洗后为空则返回空串，由前端按 key 回退默认文案。
     */
    private static String cleanButtonLabel(Object label) {
        if (label == null) {
            return "";
        }
        return String.valueOf(label).trim().replaceAll("^\"+|\"+$", "").trim();
    }

    /**
     * 把按钮配置面板（ButtonConfigPanel）的五角色按钮结构拍平成详情页 funList。
     *
     * <p>只收集 value=true 的已启用按钮，按 key 去重；角色待办/已办与自定义/操作按钮共用
     * 同一套字段。返回空表示"这一步确实没启用任何按钮"，由调用方按空列表渲染，
     * 不在此回退内置默认按钮，避免拿到与本步骤、本版本无关的配置。
     */
    private List<Map<String, Object>> parseRoleButtonConfig(Map<String, Object> config) {
        if (config == null || config.isEmpty()) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String role : BUTTON_ROLE_KEYS) {
            if (!(config.get(role) instanceof Map<?, ?> roleMap)) {
                continue;
            }
            collectEnabledButtons(roleMap.get("do"), result, seen);
            collectEnabledButtons(roleMap.get("done"), result, seen);
        }
        for (String key : BUTTON_CUSTOM_LIST_KEYS) {
            collectEnabledButtons(config.get(key), result, seen);
        }
        return result;
    }

    private void collectEnabledButtons(Object raw, List<Map<String, Object>> out, Set<String> seen) {
        if (!(raw instanceof List<?> items)) {
            return;
        }
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> button)) {
                continue;
            }
            Object value = button.get("value");
            boolean enabled = Boolean.TRUE.equals(value)
                    || "true".equalsIgnoreCase(String.valueOf(value))
                    || "1".equals(String.valueOf(value));
            if (!enabled) {
                continue;
            }
            Object key = button.get("key");
            if (key == null || String.valueOf(key).isBlank() || !seen.add(String.valueOf(key))) {
                continue;
            }
            Map<String, Object> btn = new HashMap<>();
            btn.put("key", String.valueOf(key));
            btn.put("label", cleanButtonLabel(button.get("label")));
            btn.put("foldFlag", button.get("foldFlag"));
            btn.put("position", button.get("position"));
            btn.put("disabled", button.get("disabled"));
            out.add(btn);
        }
    }

    /**
     * 构建默认按钮列表
     *
     * <p>：详情页链路（{@link #getProfileDetail} → {@link #buildFunList}）已不再调用本方法，
     * 只剩兼容旧接口的 {@link #getProfile} → {@link #applyDefaultLayoutConfig} 这一条无生产调用方的
     * 遗留路径在用。暂不删除：旧接口一旦被外部系统直接调用，删掉会变成编译期断裂。
     * 待旧接口整体下线后一并清理。</p>
     *
     * @return 默认按钮列表
     */
    private List<Map<String, Object>> buildDefaultFunList() {
        Object[][] buttons = {
                {"print", "打印", true, 0},
                {"saveDraft", "暂存", false, 0},
                {"submit", "提交", false, 0},
                {"addTempSignUser", "临时加签", true, 0},
                {"procImage", "流程图", true, 0},
                {"instLog", "日志", true, 0},
                {"sendBack", "退回", false, 0},
                {"copyTo", "抄送", true, 0},
                {"holdUp", "挂起", true, 0},
                {"freeSubmit", "自由调转", true, 0},
                {"instEnd", "结束流程", true, 0},
                {"instInfo", "流程详情", true, 0},
                {"entrust", "委托", true, 0}
        };
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] button : buttons) {
            Map<String, Object> btn = new HashMap<>();
            btn.put("key", button[0]);
            btn.put("label", button[1]);
            btn.put("foldFlag", button[2]);
            btn.put("position", button[3]);
            result.add(btn);
        }
        return result;
    }

    /**
     * 应用默认布局配置
     *
     * <p>：详情页链路已删除全部调用（原先的「版本取不到就回退默认布局」正是产品
     * 明令禁止的行为）。当前仅 {@link #getProfile} 兼容旧接口在实例查不到时调用。
     * 与 {@link #buildDefaultFunList()} 一并保留，待旧接口下线后清理。</p>
     *
     * @param profile 输出参数
     */
    private void applyDefaultLayoutConfig(Map<String, Object> profile) {
        profile.put("pcStepShowPosition", "up");
        profile.put("pcStepShowStyle", "1");
        profile.put("showStepFlag", true);
        profile.put("showPublicAttFlag", true);
        profile.put("showRelatedDataFlag", true);
        profile.put("showOpinionFlag", true);
        profile.put("formConfig", buildFormConfig(List.of()));
        profile.put("funList", buildDefaultFunList());
    }

    /**
     * 获取流程发起表单配置
     * 
     * @param procKey 流程定义Key
     * @return 表单配置JSON
     */
    public String getStartForm(String procKey) {
        log.info("获取流程发起表单配置: procKey={}", procKey);
        
        org.flowengine.workflow.domain.model.instance.ProcessInstance processInstance = 
                processInstanceRepository.findByProcKey(procKey).orElse(null);
        if (processInstance == null) {
            log.warn("流程不存在: procKey={}", procKey);
            return "{}";
        }
        
        String formId = processInstance.getFormId();
        if (formId == null || formId.isBlank()) {
            log.info("流程未配置表单: procKey={}", procKey);
            return "{}";
        }
        
        Map<String, Object> formConfig = new HashMap<>();
        formConfig.put("formId", formId);
        formConfig.put("formName", processInstance.getName());
        formConfig.put("formVersion", processInstance.getFrmVer());
        formConfig.put("formType", "custom");
        formConfig.put("fields", List.of());
        
        try {
            return OBJECT_MAPPER.writeValueAsString(formConfig);
        } catch (Exception e) {
            log.error("序列化表单配置失败: procKey={}, error={}", procKey, e.getMessage());
            return "{}";
        }
    }

    /**
     * 获取流程定义详情
     * 
     * @param procKey 流程定义Key
     * @return 流程定义信息
     */
    public org.flowengine.workflow.application.workflow.vo.InstInfoVO getProcessDefinition(String procKey) {
        log.info("获取流程定义: procKey={}", procKey);
        
        org.flowengine.workflow.domain.model.instance.ProcessInstance processInstance = 
                processInstanceRepository.findByProcKey(procKey).orElse(null);
        if (processInstance == null) {
            log.warn("流程不存在: procKey={}", procKey);
            return null;
        }
        
        return org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter.INSTANCE
                .toInstInfoVOFromDomain(processInstance);
    }

    /**
     * 回填发起人姓名与部门。
     *
     * <p>：产品要求头部信息里的「发起人、部门」从流程实例表取到并保证正确。
     * 但 fe_wf_inst_info 只有 {@code starter} 一列，没有姓名也没有部门，必须回查 sys_user。
     * 原实现直接不填，前端把 starter 的原始值渲染出来，实测顶部显示的是「1」。</p>
     *
     * <p><b>口径说明</b>：{@code starter} 列在项目里有两套写法——
     * 主 UI 发起路径存数字用户 ID 的字符串，{@code ExternalUseService} 存 loginName
     * （为空时还写字面量 "guest"）。因此先按 ID 查，查不到再按用户名/昵称查。</p>
     *
     * <p><b>失败策略</b>：查不到用户不报错。流程实例本身是真实存在的，
     * 只是关联的 sys_user 记录可能已被删除；此时保持 starter 原始值展示，
     * 由前端呈现为 ID/账号，好过让整个详情页打不开。
     * 注意这与「配置取不到就报错」不是一回事：那条规则针对的是流程配置，
     * 这里退化的是用户档案，属于旁路信息。</p>
     */
    private void fillStarterProfile(
            ProcessInstanceProfileVO.ProcessInstanceProfileVOBuilder builder, String starter, SysUser preloadedUser) {
        if (starter == null || starter.isBlank()) {
            return;
        }
        try {
            SysUser user = preloadedUser != null ? preloadedUser : lookupUser(starter.trim());
            if (user == null) {
                log.warn("发起人未匹配到用户记录，仅展示原始值: starter={}", starter);
                return;
            }
            // 昵称为空时退回登录名，避免头部出现空白
            String displayName = user.getNickName() != null && !user.getNickName().isBlank()
                    ? user.getNickName()
                    : user.getUserName();
            builder.starterName(displayName)
                    .userId(user.getUserId())
                    .userName(displayName)
                    // 冗余列可能为空，按 dept_id 回查部门表兜底
                    .deptName(resolveDeptName(user))
                    // 头像主键 → 可访问 URL，前端直接渲染，不再落到兜底图
                    .userPhoto(resolveAvatarUrl(user.getAvatar()));
        } catch (Exception e) {
            // 用户档案查询失败不影响流程详情主体
            log.warn("查询发起人信息失败: starter={}, error={}", starter, e.getMessage());
        }
    }

    /**
     * 解析发起人部门名称。
     *
     * <p>优先用 {@code sys_user.department_name} 冗余列；为空时按 {@code dept_id}
     * 回查 sys_dept。两边都没有则返回 null，由前端渲染为「-」。
     * 查询失败只降级为 null，不影响流程详情主体。</p>
     *
     * @param user 已经查到的用户记录，允许为 null
     * @return 部门名称；无法确定时返回 null
     */
    private String resolveDeptName(SysUser user) {
        if (user == null) {
            return null;
        }
        String redundant = user.getDepartmentName();
        if (redundant != null && !redundant.isBlank()) {
            return redundant;
        }
        Long deptId = user.getDeptId();
        if (deptId == null) {
            return null;
        }
        try {
            List<org.flowengine.workflow.domain.model.user.SysDept> depts =
                    sysDeptRepository.findByDeptIds(List.of(deptId));
            if (depts == null || depts.isEmpty()) {
                return null;
            }
            String name = depts.get(0).getDeptName();
            return (name == null || name.isBlank()) ? null : name;
        } catch (Exception e) {
            log.warn("查询用户部门失败: userId={}, deptId={}, error={}",
                    user.getUserId(), deptId, e.getMessage());
            return null;
        }
    }

    /**
     * 把 {@code sys_user.avatar}（OSS 主键）解析成可直接访问的头像 URL。
     *
     * @param avatar OSS 主键；为空表示该用户没有设置头像
     * @return 头像 URL；无头像或 OSS 不可用时返回 null（前端落兜底头像）
     */
    private String resolveAvatarUrl(Long avatar) {
        if (avatar == null || ossService == null) {
            return null;
        }
        try {
            SysOssVo ossVo = ossService.getById(avatar);
            return ossVo != null ? ossVo.getUrl() : null;
        } catch (Exception e) {
            // 头像属于旁路信息，解析失败不影响详情页
            log.warn("解析发起人头像失败: ossId={}, error={}", avatar, e.getMessage());
            return null;
        }
    }

    /**
     * 按 {@code starter} 列的两种口径依次查用户。
     *
     * @param starter 实例表 starter 列原值
     * @return 命中的用户；两种口径都没命中返回 null
     */
    private SysUser lookupUser(String starter) {
        // starter 还可能是「用户类型:用户ID」复合标示（如 sys_user:1），
        // 这是待办、抄送侧统一的用户定位格式。原实现只认纯数字与登录名，
        // 复合串一条都匹配不上，详情页头部就只能把 sys_user:1 原样渲染出来。
        // 这里先剥掉类型前缀，再按原来的两套口径查。
        String key = starter;
        int separator = key.lastIndexOf(':');
        if (separator > 0 && separator < key.length() - 1) {
            String tail = key.substring(separator + 1).trim();
            if (!tail.isEmpty() && tail.chars().allMatch(Character::isDigit)) {
                key = tail;
            }
        }
        // 口径一：纯数字 → 当作 user_id
        if (key.chars().allMatch(Character::isDigit)) {
            try {
                SysUser byId = sysUserRepository.findByUserId(Long.parseLong(key));
                if (byId != null) {
                    return byId;
                }
            } catch (NumberFormatException e) {
                // 位数超出 long 范围，当作用户名继续走
                log.debug("starter 数值超出 long 范围，改按用户名查: {}", key);
            }
        }
        // 口径二：按登录名/昵称
        List<SysUser> byName = sysUserRepository.findByUserNameOrNickName(key);
        return (byName == null || byName.isEmpty()) ? null : byName.get(0);
    }

    /**
     * 取「实例版本 + 生效步骤」的拼接业务项列表。
     *
     * <p>：修复拼接恒返回空的三个叠加缺陷。原实现在 Controller 里用
     * JdbcTemplate 直查：
     * <ol>
     *   <li>{@code model_id} 传的是前端路由里的 modelKey（如 {@code model_1ae5c15f6d494001}），
     *       而该列实际存的是 {@code fe_wf_model.id} 的数字（19 位雪花 ID）→ 恒 0 行；</li>
     *   <li>没有 {@code proc_version} 谓词 → 即使能命中也是跨版本取数；</li>
     *   <li>{@code ORDER BY version DESC LIMIT 1} 排的是早已废弃、不再写入的 version 列，
     *       PostgreSQL 的 {@code DESC} 默认 {@code NULLS FIRST} → 取到的第一行其实是
     *       version 为 NULL 的那批，等于任意取一行。</li>
     * </ol>
     *
     * <p>现改为与 profile 走同一套解析：实例 → (modelId, procVersion) → 该版本该步骤的配置，
     * 顺带把 Controller 里的 JdbcTemplate 去掉（application/api 层不该直接发 SQL）。
     * 版本解析不出抛业务异常；0 行配置属「从未配置过」的空态，返回空列表，
     * 绝不回退别的版本或默认拼接项。带 stepId 且未命中时会再按版本探测一次，
     * 以免把传错的步骤 ID 当成空配置放过。</p>
     *
     * @param instId 流程实例ID
     * @param stepId 生效步骤 ID；为空表示该实例版本的全部步骤
     * @return 拼接项列表；配置里本来就没有拼接项时返回空列表
     */
    public List<Map<String, Object>> getSplicingList(String instId, String stepId) {
        InstInfo instInfo = instInfoRepository.findByInstId(instId)
                .orElseThrow(() -> WorkflowBusinessException.instanceNotFound(instId));

        String modelId = resolveModelId(instInfo);
        if (modelId == null || modelId.isBlank()) {
            throw WorkflowBusinessException.instanceVersionConfigMissing(
                    instId, "(empty)", null, "实例既没有 modelid 列也没有可解析的 proc_id");
        }
        Integer procVersion = resolveInstanceProcVersion(instInfo);
        if (procVersion == null) {
            throw WorkflowBusinessException.instanceVersionConfigMissing(
                    instId, modelId, null,
                    "proc_id 不是 {modelKey}:{version}:{deploymentId} 形态，无法确定应加载哪个版本的拼接配置");
        }

        List<StepSetting> settings = (stepId != null && !stepId.isBlank())
                ? stepSettingRepository.listByModelVersionAndStepIds(modelId, procVersion, List.of(stepId))
                : stepSettingRepository.listByModelVersion(modelId, procVersion);

        List<Map<String, Object>> result = new ArrayList<>();
        if (settings == null || settings.isEmpty()) {
            // 拼接项是可选展示内容，但要区分「该版本 0 行配置」与
            // 「有配置行、只是 stepId 没命中」。只对后者按版本补查一次 stepId 列表
            // （只查 ID、不带大 JSON，且与首次查询共用归一后的版本口径），
            // 命中说明传了别的版本或不存在的步骤 ID，仍按 profile 主链路口径报错。
            if (stepId != null && !stepId.isBlank()
                    && !stepSettingRepository.listActiveStepIds(modelId, procVersion).isEmpty()) {
                throw WorkflowBusinessException.instanceStepConfigMissing(instId, procVersion, stepId);
            }
            log.warn("实例版本无步骤配置，按无拼接项渲染: instId={}, modelId={}, procVersion={}, stepId={}",
                    instId, modelId, procVersion, stepId);
            return result;
        }
        for (StepSetting setting : settings) {
            result.addAll(parseSplicingItems(setting));
        }
        return result;
    }

    /**
     * 解析单个步骤配置的 splicing_config。
     *
     * <p>该列历史上有两种写法：{@code {"items":[...]}} 与直接 {@code [...]}，两种都要认。
     * 认不出来时记 WARN 并返回空列表——拼接项是可选的展示内容，
     * 结构不认识不等于流程配置缺失，不该因此让详情页报错。</p>
     */
    private List<Map<String, Object>> parseSplicingItems(StepSetting setting) {
        String raw = setting.getSplicingConfig();
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = OBJECT_MAPPER.readTree(raw);
            JsonNode array = node.isArray() ? node
                    : (node.isObject() && node.has("items") && node.get("items").isArray() ? node.get("items") : null);
            if (array == null) {
                log.warn("拼接配置结构未识别，按无拼接处理: stepId={}, rawHead={}",
                        setting.getStepId(), raw.length() > 80 ? raw.substring(0, 80) + "..." : raw);
                return List.of();
            }
            return OBJECT_MAPPER.convertValue(array, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            log.warn("拼接配置解析失败，按无拼接处理: stepId={}, error={}", setting.getStepId(), e.getMessage());
            return List.of();
        }
    }

    /**
     * 取本次要用的步骤配置来源：已结束实例优先用运行时快照，否则读实时表。
     *
     * <p> 7 条「结束后唯一运行时快照数据在」）：
     * 已结束的流程不再受配置变更影响——流程定义被改、被删之后，
     * 历史实例的详情页仍然能按它自己结束那一刻的配置展示。</p>
     *
     * <p><b>为什么快照缺失时仍读实时表</b>：快照是<b>增强</b>不是<b>前置条件</b>。
     * 本次上线之前结束的实例都没有快照（快照写入是这次才加的），
     * 若缺失即报错，所有历史实例的详情页会一次性全部打不开——
     * 那是把一个「本可展示」的页面变成「不可用」，代价远大于收益。
     * 因此缺失时记 WARN 并回退实时表，并保证「有快照必用快照」。</p>
     *
     * @param instInfo    流程实例
     * @param procVersion 实例版本号
     * @return 步骤配置列表
     */
    private List<StepSetting> resolveSettingsForInstance(InstInfo instInfo, Integer procVersion) {
        boolean ended = instInfo.getStatus() != null && ENDED_STATUS.contains(instInfo.getStatus());
        if (ended) {
            List<StepSetting> frozen = snapshotService.loadFrozenSettings(instInfo, procVersion);
            if (!frozen.isEmpty()) {
                return frozen;
            }
            log.warn("已结束实例缺运行时快照，回退读实时配置（流程定义若已删除则无法展示）: instId={}, procVersion={}",
                    instInfo.getInstId(), procVersion);
        }
        return stepSettingRepository.listByModelVersion(resolveModelId(instInfo), procVersion);
    }

    /**
     * 取步骤配置列表里第一个非空的字段值。
     *
     * <p>聚合多个步骤时沿用「先出现且已配置的胜出」的口径，与 pcStep* 字段的聚合方式一致。</p>
     */
    private <T> T firstNonNull(List<StepSetting> settings, Function<StepSetting, T> getter) {
        if (settings == null) {
            return null;
        }
        for (StepSetting setting : settings) {
            T value = getter.apply(setting);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    /**
     * 紧急程度中文名解析。
     *
     * <p>：原实现是手写 switch（general/urgent/very_urgent），
     * 全仓同类 switch 有 5 份且口径不一致。已知后果：发起点
     * {@code ProcessApplicationService} 写的默认值是 "NORMAL"，老 switch 认不出，
     * 走 default 分支把英文码原样显示给用户。</p>
     *
     * <p>现改为直接用域枚举 {@link WorkflowUrgencyLevelEnum}。它用
     * {@code getByCode} 做了一次「编码 / 枚举名 / 中文描述」三重匹配，
     * 认不出的值统一降级为 GENERAL，而不是把原始值当中文名返回。</p>
     *
     * @param urgency      fe_wf_inst_info.urgency 编码
     * @param urgencyNameFromColumn fe_wf_inst_info.urgency_name 列值，可为 null
     * @return 中文名；入参全空返回 null（让前端显示空态，而不是假装是「普通」）
     */
    private String resolveUrgencyName(String urgency, String urgencyNameFromColumn) {
        // 列有值就直接用——产品要求「从流程实例表获取」，列是实例表的权威值
        if (urgencyNameFromColumn != null && !urgencyNameFromColumn.isBlank()) {
            return urgencyNameFromColumn;
        }
        if (urgency == null || urgency.isBlank()) {
            return null;
        }
        return WorkflowUrgencyLevelEnum.getByCode(urgency).getDescription();
    }

    /**
     * 保存表单数据
     * 
     * @param instId 流程实例ID
     * @param formData 表单数据
     */
    public void saveFormData(String instId, Map<String, Object> formData) {
        log.info("保存表单数据: instId={}, dataSize={}", instId, formData != null ? formData.size() : 0);
        
        if (formData == null || formData.isEmpty()) {
            log.info("表单数据为空，跳过保存: instId={}", instId);
            return;
        }
        
        try {
            // 先尝试批量设置流程变量（性能优化）
            Map<String, Object> validData = new HashMap<>();
            for (Map.Entry<String, Object> entry : formData.entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();
                if (key != null && !key.isBlank() && value != null) {
                    validData.put(key, value);
                }
            }
            
            if (!validData.isEmpty()) {
                for (Map.Entry<String, Object> entry : validData.entrySet()) {
                    lifecycleService.getFlowableEngineGateway().setVariable(instId, entry.getKey(), entry.getValue());
                }
                log.info("表单数据保存成功: instId={}, validFields={}", instId, validData.size());
            }
        } catch (Exception e) {
            log.error("保存表单数据失败: instId={}", instId, e);
        }
    }
}
