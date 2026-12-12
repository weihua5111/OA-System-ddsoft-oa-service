package org.flowengine.workflow.domain.gateway;

import org.flowengine.workflow.domain.model.task.EngineTask;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Flowable 流程引擎网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」。
 * {@code FlowModelApplicationService} 与 {@code ModelDesignApplicationService} 此前直接注入
 * {@code org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService}，
 * 在 A0-2 第 1 批的分包开灯规则下产生 6 条违规（两个类各 3 条：构造器参数 / 字段 / 方法调用）。
 * 本接口把「应用层真正需要的两个引擎动作」提升为 domain 端口，由 infrastructure 适配器实现，
 * 应用层从此只面向本接口编程。
 *
 * <p><b>绞杀者模式：只放当前真正被调用的方法</b>。{@code FlowableEngineService} 有 96 个 public 方法、
 * 约 65KB，这里<b>刻意不整体搬运</b>——按需长出来，避免端口退化成引擎 API 的镜像。
 * 后续若某个应用服务需要引擎的第三个动作，再按同样方式逐个加进来。
 *
 * <p><b>返回类型一律用领域语义</b>：{@link #deployProcess} 底层引擎返回
 * {@code org.flowable.engine.repository.Deployment}，那是 Flowable 的类型，既不是本仓的领域模型，
 * 也会把引擎 API 漏进 domain（domain 模块根本没有 flowable 依赖）。因此端口只暴露调用方真正需要的
 * 「部署 ID」这一个值，由适配器负责做外层类型 → 领域语义的收敛。
 *
 */
public interface FlowableEngineGateway {

    /**
     * 部署流程定义（BPMN XML）。
     *
     * <p><b>做什么</b>：把一份 BPMN 2.0 XML 交给流程引擎登记为可运行的流程定义，
     * 并返回这次部署的唯一标识（deploymentId）。
     *
     * <p><b>不做什么</b>：不校验模型是否存在、不改模型状态、不递增版本号、不写业务库任何一张表——
     * 这些全是调用方（application 层）的事，本端口只负责「把 XML 递进去、把部署 ID 递出来」。
     * 同样<b>不吞异常</b>：BPMN 不合法、XML 无法解析等引擎异常按原样向上抛，
     * 由调用方决定如何翻译成对用户友好的提示。
     *
     * @param processKey   流程定义 Key（对应 {@code fe_wf_model.model_key}），同时作为 deployment 的
     *                     key 与 category
     * @param processName  流程名称（对应 {@code fe_wf_model.name}），登记为 deployment 的 name
     * @param bpmnXml      BPMN 2.0 XML 内容
     * @param modelVersion 业务模型版本号。<b>当前引擎实现已忽略该参数</b>（保留仅为不改变既有调用契约，
     *                     避免把「传了没用」这件事变成调用方的隐藏负担）；传 {@code null} 亦可
     * @return 部署 ID（对应 {@code fe_wf_model.proc_deployment_id}），由调用方持久化
     * @throws org.flowable.common.engine.api.FlowableException 引擎侧部署失败（BPMN 非法、XML 无法解析等）时原样抛出
     */
    String deployProcess(String processKey, String processName, String bpmnXml, Integer modelVersion);

    /**
     * 撤销部署：删除指定流程定义 Key 下的全部已部署记录。
     *
     * <p><b>做什么</b>：按流程定义 Key 找到所有关联 deployment 并逐个删除（非级联）。
     *
     * <p><b>不做什么</b>：不碰业务库（{@code fe_wf_model} 的 status / version / bpmn_xml_hash 一律不动），
     * 不删运行中的流程实例，<b>不吞异常</b>——若该流程仍有运行中的实例，
     * 删除会失败并把失败原因向上抛，由调用方翻译成「存在运行中的流程实例，无法取消发布」。
     *
     * <p><b>幂等</b>：Key 为 null / 空白，或该 Key 下没有任何已部署记录时，静默返回，不视为错误。
     *
     * @param processDefinitionKey 流程定义 Key（对应 {@code fe_wf_model.model_key}）
     * @throws RuntimeException 存在运行中的流程实例导致删除失败时抛出
     */
    void undeployProcess(String processDefinitionKey);

    // ====================  第 6 批新增 ====================
    // 背景：FreeFlowApplicationService / ProcessInstanceDraftService / ProcessInstanceQueryService
    // 此前直接注入 FlowableEngineService 产生 application→infrastructure 反向依赖。
    // 按绞杀者范式，只把这三个 service 当前真正调用的引擎动作逐个提升为端口方法，
    // 返回类型一律收敛为 JDK 类型或 void（引擎的 ProcessInstance 等 Flowable 原生类型不外泄）。

    /**
     * 启动流程实例。
     *
     * <p><b>做什么</b>：按流程定义 Key 启动一个新实例，businessKey 用业务侧生成的实例 ID，
     * variables 为流程变量（null 时引擎侧按空 Map 处理）。
     * <p><b>不做什么</b>：不写业务库任何一张表（fe_wf_inst_info 由调用方负责）；
     * <b>不吞异常</b>——启动失败（定义不存在、引擎异常）原样上抛。
     * <p>底层引擎返回 {@code org.flowable.engine.runtime.ProcessInstance}，当前调用方
     * （FreeFlowApplicationService）不消费该返回值，故端口声明为 void，做类型收敛。
     *
     * @param processDefinitionKey 流程定义 Key
     * @param businessKey         业务键（此处传 instId）
     * @param variables           流程变量，可为 null
     */
    void startProcessInstance(String processDefinitionKey, String businessKey, Map<String, Object> variables);

    /**
     * 办理（完成）指定任务。
     *
     * <p><b>做什么</b>：把 taskId 对应的任务标记为完成，variables 为本次办理提交的流程变量
     * （null 时引擎侧按空 Map 处理）。
     * <p><b>不做什么</b>：不改业务库实例状态（由调用方决定）；<b>不吞异常</b>。
     *
     * @param taskId    任务 ID
     * @param variables 流程变量，可为 null
     */
    void completeTask(String taskId, Map<String, Object> variables);

    /**
     * 删除（终止）运行中的流程实例。
     *
     * <p><b>做什么</b>：按实例 ID 删除流程实例，deleteReason 记录删除原因。
     * <p><b>不做什么</b>：不碰业务库；<b>不吞异常</b>。
     *
     * @param processInstanceId 流程实例 ID
     * @param deleteReason      删除原因
     */
    void deleteProcessInstance(String processInstanceId, String deleteReason);

    /**
     * 查询实例的历史任务时间线（已办节点）。
     *
     * @param processInstanceId 流程实例 ID
     * @return 时间线条目列表，每项为字段名→值的 Map；未命中返回空列表
     */
    List<Map<String, Object>> getHistoricTaskTimeline(String processInstanceId);

    /**
     * 查询实例的运行中任务时间线（待办节点）。
     *
     * @param processInstanceId 流程实例 ID
     * @return 时间线条目列表，每项为字段名→值的 Map；未命中返回空列表
     */
    List<Map<String, Object>> getRunningTaskTimeline(String processInstanceId);

    /**
     * 查询用户办理过的流程实例 ID 列表。
     *
     * @param userId 用户 ID
     * @return 实例 ID 列表；未命中返回空列表
     */
    List<String> getHandledInstanceIds(String userId);

    /**
     * 判断指定用户在该流程实例上是否承担过任务（已办或在办）。
     *
     * <p>：{@link #getHandledInstanceIds(String)} 只能回答
     * 「这个人办过哪些实例」，答不了「这个人是不是这个实例的办理人」——
     * 调用方若拿它的返回值做成员判定，就得把该用户全部历史实例拉进内存才能取一个布尔值。
     * 访问控制是逐请求的高频路径，这里给一条按实例收敛的查询。</p>
     *
     * <p><b>为什么刻意不加 {@code .finished()}</b>：{@code getHandledInstanceIds} 带
     * {@code finished()} 是因为它服务于「我办过的」列表；访问控制要认的是
     * 「这个人在这个实例上有没有经手过」，在办待办同样构成经手，
     * 否则待办列表点进详情会被自己写的守卫挡下。</p>
     *
     * <p><b>instId 口径</b>：沿用 {@code getHandledInstanceIds} 的既有假设——
     * Flowable 的 {@code processInstanceId} 与业务侧 {@code fe_wf_inst_info.inst_id} 同值
     * （该方法把引擎返回的 id 直接喂给 {@code criteria.setInstIds} 查业务表，已隐含这层等价）。</p>
     *
     * @param instId  流程实例 ID
     * @param userId  用户 ID
     * @return 该用户在该实例上存在任务记录则返回 true
     */
    boolean hasTaskForUser(String instId, String userId);

    /**
     * 生成流程实例 ID（业务侧 instId，非引擎主键）。
     *
     * @return 实例 ID
     */
    String generateInstId();

    /**
     * 设置流程变量。
     *
     * @param executionId  执行 ID（流程实例 ID）
     * @param variableName 变量名
     * @param value        变量值
     * @return 是否写入成功
     */
    boolean setVariable(String executionId, String variableName, Object value);

    /**
     * 查询流程实例的全部变量。
     *
     * @param executionId 执行 ID（流程实例 ID）
     * @return 变量 Map；未命中返回空 Map
     */
    Map<String, Object> getVariables(String executionId);

    // ====================  第 6 批（第二批新增） ====================
    // 背景：ProcessInstanceLifecycleService 此前直接注入 FlowableEngineService，
    // 按绞杀者范式把它的引擎动作逐个提升为端口方法。返回类型一律收敛为 JDK 类型或 void。

    /**
     * 挂起（暂停）流程实例。
     *
     * <p><b>不做什么</b>：不碰业务库状态；<b>不吞异常</b>。
     *
     * @param processInstanceId 流程实例 ID
     */
    void suspendProcessInstance(String processInstanceId);

    /**
     * 激活（恢复）被挂起的流程实例。
     *
     * <p><b>不做什么</b>：不碰业务库状态；<b>不吞异常</b>。
     *
     * @param processInstanceId 流程实例 ID
     */
    void activateProcessInstance(String processInstanceId);

    /**
     * 终止流程实例（业务语义的「停止流程」，与 delete 的区别由引擎实现决定）。
     *
     * <p><b>不做什么</b>：不碰业务库；<b>不吞异常</b>。
     *
     * @param processInstanceId 流程实例 ID
     * @param reason            终止原因
     */
    void stopProcessInstance(String processInstanceId, String reason);

    /**
     * 判断流程实例当前是否仍在引擎中运行（未结束）。
     *
     * <p><b>为什么是这个签名</b>：调用方原本拿引擎的
     * {@code org.flowable.engine.history.HistoricProcessInstance} 做
     * {@code histInst != null && histInst.getEndTime() == null} 判断，
     * Flowable 类型不能漏进 domain，故收敛为布尔语义。
     *
     * <p>20261130-chenweihua：实现侧改查运行时实例表，历史表查询失败被吞成 null 时会
     * 静默判成「已结束」，导致终止/删除跳过引擎动作。本方法只回答「引擎里是否还活着」。
     *
     * @param processInstanceId 流程实例 ID
     * @return {@code true} 表示引擎中存在该实例且尚未结束；不存在或已结束返回 {@code false}
     */
    boolean isInstanceRunningInEngine(String processInstanceId);

    /**
     * 由业务主键反查引擎侧真正的流程实例 ID。
     *
     * <p> 自审修正）：必须存在这个转换。
     * 启动时 {@code startProcessInstance} 传的是 {@code businessKey = fe_wf_inst_info.inst_id}，
     * Flowable 会自行分配 {@code ACT_HI_PROCINST.ID_}，两者<b>不相等</b>（实测库上
     * {@code ID_ = inst_id} 命中 0 行、{@code BUSINESS_KEY_ = inst_id} 命中全部）。
     * 而 {@code isInstanceRunningInEngine / stopProcessInstance / deleteProcessInstance}
     * 内部都按 {@code ID_} 查，直接传 {@code instId} 会恒查不到 —— 守卫永远判定「已结束」，
     * 引擎操作永远不执行。因此凡是拿业务 instId 去操作引擎，必须先过这一层折算。
     *
     * @param businessKey 业务实例 ID，即 fe_wf_inst_info.inst_id
     * @return 引擎侧 procInstId；查不到返回 null，调用方需自行决定是否退回原值
     */
    String findProcInstIdByBusinessKey(String businessKey);

    /**
     * 统计某人名下的待办任务数。
     *
     * @param userId 用户 ID
     * @return 待办任务数量
     */
    long countTasksByAssignee(String userId);

    /**
     * 统计某人已办（历史任务）数量。
     *
     * @param userId 用户 ID
     * @return 已办任务数量
     */
    long countHistoricTasksByAssignee(String userId);

    /**
     * 统计某人发起的、仍在运行的流程实例数。
     *
     * @param userId 发起人 ID
     * @return 运行中实例数量
     */
    long countRunningInstancesByStarter(String userId);

    /**
     * 统计某人发起的、已完成的流程实例数。
     *
     * @param userId 发起人 ID
     * @return 已完成实例数量
     */
    long countCompletedInstancesByStarter(String userId);

    /**
     * 统计某人发起过的全部流程实例数（历史口径）。
     *
     * @param userId 发起人 ID
     * @return 历史实例总数
     */
    long countHistoricProcessInstancesByStarter(String userId);

    /**
     * 生成流程实例的流转轨迹图（SVG）。
     *
     * @param processInstanceId 流程实例 ID
     * @return SVG 字符串；未命中返回实现方约定值（调用方按空值处理）
     */
    String getProcessTraceSvg(String processInstanceId);

    /**
     * 统计某人在指定流程下的待办任务数。
     *
     * @param userId  用户 ID
     * @param procKey 流程定义 Key
     * @return 待办任务数量
     */
    long countTasksByAssigneeAndProcKey(String userId, String procKey);

    // ====================  AD-002 第一批新增（TaskSignService 注入端口化） ====================
    // 背景：TaskSignService（加签/减签/临时会签）此前直接注入 FlowableEngineService，
    // 按绞杀者范式把它当前真正调用的引擎动作逐个提升为端口方法。
    // 返回类型一律收敛为 JDK 类型或 void（引擎的 Task 等 Flowable 原生类型不外泄）。

    /**
     * 加签：为流程实例当前任务追加候选办理人。
     *
     * <p><b>做什么</b>：按 instId 找运行中任务，stepId 非空时只匹配该步骤的任务，
     * 把 targetUserId 加为候选用户。<b>不吞异常</b>：实例ID/目标用户为空抛
     * {@code IllegalArgumentException}，无可操作任务或未找到指定步骤任务抛
     * {@code FlowableObjectNotFoundException}，文案由引擎侧给出，原样上抛。
     *
     * @param instId       流程实例 ID
     * @param stepId       步骤 ID（任务定义 Key），null/空白时匹配实例下全部任务
     * @param targetUserId 目标用户 ID
     * @param signType     会签类型（"parallel"/"sequential"；当前引擎实现忽略该参数，
     *                     保留仅为不改变既有调用契约）
     */
    void addSign(String instId, String stepId, String targetUserId, String signType);

    /**
     * 减签：从流程实例当前任务移除候选办理人。
     *
     * <p>参数语义与 {@link #addSign} 对称（instId/stepId/targetUserId），
     * 异常口径相同：空参抛 {@code IllegalArgumentException}，
     * 无任务/未匹配步骤抛 {@code FlowableObjectNotFoundException}，原样上抛。
     *
     * @param instId       流程实例 ID
     * @param stepId       步骤 ID（任务定义 Key），null/空白时匹配实例下全部任务
     * @param targetUserId 要移除的用户 ID
     */
    void removeSign(String instId, String stepId, String targetUserId);

    /**
     * 获取会签用户列表（实例当前任务的办理人去重集合）。
     *
     * <p>instId 为空抛 {@code IllegalArgumentException("流程实例ID不能为空")}，原样上抛；
     * stepId 非空时只统计该步骤的任务。无任务返回空列表。
     *
     * @param instId 流程实例 ID
     * @param stepId 步骤 ID（任务定义 Key），可为 null
     * @return 办理人用户 ID 列表
     */
    List<String> getSignUsers(String instId, String stepId);

    /**
     * 获取会签进度（totalCount/completedCount/pendingCount 等键值）。
     *
     * <p>instId 或 stepId 为空返回空 Map（引擎侧既有口径，不抛异常）。
     *
     * @param instId 流程实例 ID
     * @param stepId 步骤 ID（任务定义 Key）
     * @return 进度信息 Map
     */
    Map<String, Object> getSignProgress(String instId, String stepId);

    /**
     * 为指定任务追加候选用户。
     *
     * <p><b>不吞异常</b>：任务不存在等引擎异常原样上抛。
     *
     * @param taskId 任务 ID
     * @param userId 候选用户 ID
     */
    void addCandidateUser(String taskId, String userId);

    /**
     * 查询任务的当前办理人（assignee）。
     *
     * <p><b>为什么是这个签名</b>：调用方原本拿引擎的 {@code org.flowable.task.api.Task}
     * 只读 {@code getAssignee()} 一个值，Flowable 类型不能漏进 domain，
     * 故收敛为「任务办理人」这一个字符串。任务不存在返回 null；
     * 引擎查询异常原样上抛，由调用方决定如何兜底（TaskSignService 自行 catch）。
     *
     * @param taskId 任务 ID
     * @return 任务办理人；任务不存在或无办理人返回 null
     */
    String findTaskAssignee(String taskId);

    // ====================  AD-002 第二批新增（执行/转交/委托/回退服务注入端口化） ====================
    // 背景：TaskExecutionService / TaskForwardService / BatchDelegateTaskApplicationService
    // 此前直接注入 FlowableEngineService，按绞杀者范式把它们当前真正调用的引擎动作
    // 逐个提升为端口方法。返回类型一律收敛为 JDK 类型 / 领域投影或 void
    // （引擎的 Task 等 Flowable 原生类型不外泄）。

    /**
     * 按任务 ID 查询引擎任务（领域投影）。
     *
     * <p><b>为什么是这个签名</b>：调用方原本拿引擎的 {@code org.flowable.task.api.Task}
     * 做「任务是否存在」判断并读 {@code getAssignee()} / {@code getTaskDefinitionKey()}，
     * Flowable 类型不能漏进 domain，故收敛为 {@link EngineTask} 三字段投影。
     * <b>任务不存在返回 null</b>（与迁移前 {@code Task == null} 判断逐字等价）；
     * 「任务存在但无办理人」时投影的 assignee 为 null，两种情况不可混淆
     * （因此不复用 {@link #findTaskAssignee}——它把这两种情况都收敛成 null）。
     * 引擎查询异常原样上抛。
     *
     * @param taskId 任务 ID
     * @return 任务投影；任务不存在返回 null
     */
    EngineTask findTaskById(String taskId);

    // ====================  AD-002 第三批新增（TaskSupportService 注入端口化） ====================

    /**
     * 按任务 ID 查询历史任务（领域投影）。
     *
     * <p>20261212-chenweihua：TaskSupportService.guessStepIdFromTaskId 在运行时任务
     * 查不到时回退历史表取 taskDefinitionKey。引擎返回的
     * {@code org.flowable.task.api.history.HistoricTaskInstance} 是 Flowable 类型，
     * 不能漏进 domain，故与 {@link #findTaskById} 同口径收敛为 {@link EngineTask} 投影。
     * <b>任务不存在返回 null</b>；引擎侧查询失败时由 FlowableEngineService 既有实现
     * 记 warn 并返回 null（该降级口径在引擎服务内，适配器不再叠加 try-catch）。
     *
     * @param taskId 任务 ID
     * @return 历史任务投影；任务不存在返回 null
     */
    EngineTask findHistoricTaskById(String taskId);

    /**
     * 查询流程实例当前活动任务列表（按任务创建时间升序，引擎侧既有排序）。
     *
     * <p>返回 {@link EngineTask} 投影列表，Flowable 类型不外泄；
     * 引擎返回 null 时原样返回 null（薄委托，不做兜底替换）。
     *
     * @param processInstanceId 引擎侧流程实例 ID
     * @return 活动任务投影列表
     */
    List<EngineTask> listActiveTasksByInstanceId(String processInstanceId);

    /**
     * 把流程实例定向跳转到目标步骤（自动化条件决策校正用）。
     *
     * <p><b>不吞异常</b>：引擎异常原样上抛。
     *
     * @param procInstId   引擎侧流程实例 ID
     * @param targetStepId 目标步骤 ID（任务定义 Key）
     * @return 是否跳转成功（流程已走到结束事件等场景返回 false，由调用方决定如何留痕）
     */
    boolean redirectToStep(String procInstId, String targetStepId);

    /**
     * 驳回任务到上一步骤。
     *
     * <p><b>不吞异常</b>：任务不存在抛 {@code FlowableObjectNotFoundException}，原样上抛。
     *
     * @param taskId 任务 ID
     * @param reason 驳回原因（引擎侧写入 {@code __reject_reason} 变量）
     */
    void rejectToPreviousStep(String taskId, String reason);

    /**
     * 驳回任务（引擎侧按变量驱动回退）。
     *
     * <p><b>参数顺序逐字沿用引擎签名</b> {@code (taskId, reason, targetStepId)}。
     * 调用点（TaskExecutionService.rejectTaskToStep / handleBackTask / handleRejectTask）
     * 历史上曾传 {@code (taskId, 目标步骤, 意见)}，与引擎参数名语义错位，致回退目标错乱；
     * 现已修正为 {@code (taskId, 意见/reason, 目标步骤)}，与本签名一致。
     *
     * @param taskId       任务 ID
     * @param reason       驳回原因（引擎侧写入 {@code __reject_reason} 变量）
     * @param targetStepId 目标步骤 ID（非空时写入 {@code __reject_target_step} 变量）
     */
    void rejectTask(String taskId, String reason, String targetStepId);

    /**
     * 获取可驳回的历史步骤列表（解析已完成 userTask 节点，按时间去重）。
     *
     * @param taskId 任务 ID
     * @return 可驳回步骤列表（字段名→值的 Map）；引擎侧口径原样返回
     */
    List<Map<String, Object>> getRejectableSteps(String taskId);

    /**
     * 取「退回上一步」的唯一候选步骤（来源步骤）。
     *
     * <p>当前任务是流程第一步（无来源步骤）返回 null；任务不存在时引擎抛
     * {@code FlowableObjectNotFoundException}，原样上抛（调用方不得吞成「没有上一步」）。
     *
     * @param taskId 任务 ID
     * @return 上一步信息（单条 Map）；无来源步骤返回 null
     */
    Map<String, Object> getPreviousSourceStep(String taskId);

    /**
     * 收回（撤回）流程：把流程从当前步骤退回到上一步骤（引擎动态节点迁移）。
     *
     * <p><b>不吞异常</b>：引擎异常原样上抛。收回资格校验由调用方负责。
     *
     * @param instId  流程实例 ID（业务侧 instId，引擎侧折算由实现承载）
     * @param userId  撤回操作人 ID
     * @param opinion 撤回意见
     */
    void withdrawProcess(String instId, String userId, String opinion);

    /**
     * 签收任务（从候选池领取）。
     *
     * <p><b>不吞异常</b>：引擎异常原样上抛。
     *
     * @param taskId 任务 ID
     * @param userId 签收人 ID
     */
    void claimTask(String taskId, String userId);

    /**
     * 取消签收任务（释放回待签收池）。
     *
     * <p><b>不吞异常</b>：引擎异常原样上抛。
     *
     * @param taskId 任务 ID
     */
    void unclaimTask(String taskId);

    /**
     * 从任务移除候选用户。
     *
     * <p><b>不吞异常</b>：引擎异常原样上抛（调用方自行 catch 留痕）。
     *
     * @param taskId 任务 ID
     * @param userId 要移除的候选用户 ID
     */
    void removeCandidateUser(String taskId, String userId);

    /**
     * 转派任务：把任务 assignee 改给目标用户。
     *
     * <p><b>不吞异常</b>：引擎异常原样上抛（调用方自行 catch 留痕）。
     *
     * @param taskId       任务 ID
     * @param targetUserId 目标用户 ID
     */
    void transferTask(String taskId, String targetUserId);

    /**
     * 委托任务（Flowable delegateTask，任务置 delegationState=PENDING）。
     *
     * <p><b>不吞异常</b>：引擎异常原样上抛。
     *
     * @param taskId       任务 ID
     * @param targetUserId 受托人 ID
     */
    void delegateTask(String taskId, String targetUserId);

    // ==================== AD-002 第五批新增（TaskQueryService / ProcessDefinitionApplicationService 注入端口化） ====================

    /**
     * 获取任务流程变量（任务办理详情用）。
     *
     * <p>薄委托 {@code FlowableEngineService#getTaskVariables}，
     * 返回值原样透传，异常不吞。
     *
     * @param taskId 任务ID
     * @return 流程变量 Map（引擎侧口径）
     */
    Map<String, Object> getTaskVariables(String taskId);

    /**
     * 批量查询 deployment 的 category_（发起页 modelKey 反查用）。
     *
     * <p>薄委托 {@code FlowableEngineService#getDeploymentCategoryBatch}，
     * 必须在 Flowable 数据源查询，返回值原样透传（含其内部异常兜底口径）。
     *
     * @param deploymentIds 部署ID集合
     * @return deploymentId → category_ 映射
     */
    Map<String, String> getDeploymentCategoryBatch(Collection<String> deploymentIds);

    /**
     * 批量查询 deployment 的部署时间（recent 排序用）。
     *
     * <p>薄委托 {@code FlowableEngineService#getDeploymentTimeBatch}，
     * 返回值原样透传（含其内部异常兜底口径）。
     *
     * @param deploymentIds 部署ID集合
     * @return deploymentId → 部署时间毫秒值映射
     */
    Map<String, Long> getDeploymentTimeBatch(Collection<String> deploymentIds);

    /**
     * 查询单个 deployment 的 category_（resolveModelId 反查用）。
     *
     * <p>薄委托 {@code FlowableEngineService#getDeploymentCategory}，
     * 返回值原样透传，异常不吞。
     *
     * @param deploymentId 部署ID
     * @return category_（可能为 null）
     */
    String getDeploymentCategory(String deploymentId);

    // ==================== AD-002 第六批新增（SubmitPostProcess/StartStep/ProcessInfo 注入端口化） ====================

    /**
     * 查询历史流程实例（结束判定用，最小投影只带 endTime）。
     *
     * <p>薄委托 {@code FlowableEngineService#getHistoricProcessInstance}：
     * 引擎服务内部已对查询异常吞掉并返回 null（防御口径），本适配器不再叠加 try-catch，
     * 历史实例不存在时返回 null，与迁移前调用点的 null 判断逐字等价。
     *
     * @param processInstanceId 引擎流程实例ID
     * @return 历史实例投影；不存在返回 null
     */
    org.flowengine.workflow.domain.model.instance.EngineHistoricProcessInstance findHistoricProcessInstance(String processInstanceId);

    /**
     * 按流程定义 Key 统计历史流程实例数（resolveProcInstId 兼容历史实例用）。
     *
     * <p>薄委托 {@code FlowableEngineService#countHistoricProcessInstances}，
     * 参数语义沿用引擎侧（processDefinitionKey 过滤），返回值原样透传，异常不吞。
     *
     * @param processDefinitionKey 流程定义Key（调用点传业务 instId 兼容历史实例，口径由调用方承载）
     * @return 历史实例数量
     */
    long countHistoricProcessInstances(String processDefinitionKey);

    /**
     * 列出流程实例的全部历史活动（按 start_time 升序，排序由引擎侧承载）。
     *
     * <p>薄委托 {@code FlowableEngineService#listAllHistoricActivities}，
     * 逐元素收敛为 {@link org.flowengine.workflow.domain.model.instance.EngineHistoricActivity}；
     * 时间按系统默认时区转 LocalDateTime（与迁移前应用层 toLocalDateTime 逐字同口径）。
     *
     * @param processInstanceId 引擎流程实例ID
     * @return 历史活动列表；引擎返回 null 时原样返回 null（薄委托）
     */
    List<org.flowengine.workflow.domain.model.instance.EngineHistoricActivity> listAllHistoricActivities(String processInstanceId);

    /**
     * 列出流程实例的历史任务（按 start_time 升序，排序由引擎侧承载）。
     *
     * <p>薄委托 {@code FlowableEngineService#listHistoricTasks}，
     * 逐元素收敛为 {@link org.flowengine.workflow.domain.model.task.EngineHistoricTask}；
     * 时间按系统默认时区转 LocalDateTime（与迁移前应用层 toLocalDateTime 逐字同口径）。
     *
     * @param processInstanceId 引擎流程实例ID
     * @return 历史任务列表；引擎返回 null 时原样返回 null（薄委托）
     */
    List<org.flowengine.workflow.domain.model.task.EngineHistoricTask> listHistoricTasks(String processInstanceId);

    /**
     * 获取运行中的活动节点 ID 列表（时间线「进行中」判定用）。
     *
     * <p>薄委托 {@code FlowableEngineService#getRunningActiveActivities}，
     * 返回值原样透传，异常不吞。
     *
     * @param processInstanceId 引擎流程实例ID
     * @return 活动 ID 列表
     */
    List<String> getRunningActiveActivities(String processInstanceId);

    /**
     * 判断流程实例是否已结束（ACT_HI_PROCINST.end_time_ 非空）。
     *
     * <p>薄委托 {@code FlowableEngineService#isProcessFinished}，异常不吞
     * （与 {@link #findHistoricProcessInstance} 的引擎内部吞异常口径刻意不同，
     * 两个调用点迁移前各走各的，不得互换）。
     *
     * @param processInstanceId 引擎流程实例ID
     * @return true=已结束
     */
    boolean isProcessFinished(String processInstanceId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按引擎流程实例 ID 反查业务实例 ID（businessKey）。
     * <p>第八批：薄委托 {@code FlowableEngineService.findInstIdByProcInstId}，
     * 查不到返回 null，不做兜底替换（调用方自行回落 procInstId）。
     */
    String findInstIdByProcInstId(String procInstId);

    /**
     * 按流程定义 ID 查引擎流程定义读侧投影（仅 key 一个消费字段）。
     * <p>第八批：薄委托 {@code FlowableEngineService.getProcessDefinition}，
     * 定义不存在返回 null（与迁移前 {@code ProcessDefinition == null} 判断逐字等价）。
     */
    org.flowengine.workflow.domain.model.definition.EngineProcessDefinition findProcessDefinition(String processDefinitionId);

    /**
     * 沿 BPMN 出线推导任务的下一批节点信息（stepId/stepName/stepType 键集由引擎侧承载）。
     * <p>第八批：薄委托 {@code FlowableEngineService.getNextStepInfosByTaskId}，返回值不做加工。
     */
    List<Map<String, Object>> getNextStepInfosByTaskId(String taskId, Map<String, Object> variables);

    /**
     * 取任务所属流程定义的全部 UserTask（自由提交候选，键集由引擎侧承载）。
     * <p>第八批：薄委托 {@code FlowableEngineService.getAllUserTasksByTaskId}，返回值不做加工。
     */
    List<Map<String, Object>> getAllUserTasksByTaskId(String taskId);

    /**
     * 按流程定义批量取一批步骤的 BPMN 候选用户（一次解析模型，内存分发）。
     * <p>第八批：薄委托 {@code FlowableEngineService.getCandidateUsersBatch}，返回值不做加工。
     */
    Map<String, List<String>> getCandidateUsersBatch(java.util.Collection<String> stepIds, String procKey);

    /**
     * 清理某部署的全部历史数据（ACT_HI_*）。
     * <p>第八批：薄委托 {@code FlowableEngineService.cleanHistoricDataByDeploymentId}，
     * 引擎抛什么就往上抛什么，彻底删除的调用顺序由 application 承载。
     */
    void cleanHistoricDataByDeploymentId(String deploymentId);

    /**
     * 删除部署（cascade=true 会清理 ACT_RU_*）。
     * <p>第八批：薄委托 {@code FlowableEngineService.deleteDeployment}。
     */
    void deleteDeployment(String deploymentId);

    // ==================== wfapi1 新增（M3 workflow api 层瘦身，薄委托） ====================

    /**
     * 按流程实例取待办任务轻量信息（taskId/taskName/assignee/createTime 键集由引擎侧承载）。
     * <p>wfapi1：薄委托 {@code FlowableEngineService.getPendingTasksByInstanceId}，
     * 返回值不做加工（ExternalUseLegacyController getSteps/submit 消费）。
     */
    List<Map<String, Object>> getPendingTasksByInstanceId(String processInstanceId);

    /**
     * 转发任务（保留转发语义变量 __action=forward 与 opinion，再转派办理人）。
     * <p>wfapi1：薄委托 {@code FlowableEngineService.forwardTask}，三参原样转交，
     * 任务不存在/目标用户为空的异常文案由引擎侧承载，适配器不吞不改。
     */
    void forwardTask(String taskId, String targetUserId, String opinion);

    /**
     * 取流程实例已完成的历史 userTask 活动（按结束时间倒序，引擎侧过滤与排序）。
     * <p>wfapi1：薄委托 {@code FlowableEngineService.getHistoricActiveActivities}，
     * 逐元素 {@code HistoricActivityInstance → EngineHistoricActivity} 类型收敛
     * （与 {@link #listAllHistoricActivities} 同口径）；调用方只消费 activityId，
     * 顺序由引擎侧承载，适配器不重排。
     */
    List<org.flowengine.workflow.domain.model.instance.EngineHistoricActivity> getHistoricActiveActivities(String processInstanceId);

    /**
     * 按 Flowable 流程定义 ID 反查部署 ID。
     * <p>wfapi1：薄委托 {@code FlowableEngineService.getProcessDefinition} 后取
     * {@code getDeploymentId()} 这一层类型收敛（ModelIdResolver 兜底路径只消费该值），
     * 定义不存在返回 null，引擎异常不吞原样上抛（调用方自带 try/catch 兜底）。
     */
    String findDeploymentIdByProcessDefinitionId(String processDefinitionId);

    // ==================== AD-002 第九批新增（ExternalUse/FlowableModelEditor 注入端口化，薄委托） ====================

    /**
     * 启动流程实例并返回实例投影（外部发起通道消费实例 ID 与 null/非 null 语义）。
     * <p>第九批：薄委托 {@code FlowableEngineService.startProcessInstance}，
     * {@code ProcessInstance → EngineProcessInstance} 类型收敛；引擎返回 null
     * 时投影为 null（与迁移前 {@code processInstance != null} 判断逐字等价），
     * 引擎异常不吞原样上抛（调用方自带 try/catch 兜底）。
     * <p>与 {@link #startProcessInstance(String, String, Map)}（void 版，
     * FreeFlowApplicationService 不消费返回值）刻意分立，不可互换。
     *
     * @param processDefinitionKey 流程定义 Key
     * @param businessKey          业务键（可为 null）
     * @param variables            流程变量（null 时引擎侧按空 Map 处理）
     * @return 实例投影；引擎返回 null 时为 null
     */
    org.flowengine.workflow.domain.model.instance.EngineProcessInstance startProcessInstanceWithResult(
            String processDefinitionKey, String businessKey, Map<String, Object> variables);

    /**
     * 以指定资源名部署 BPMN 文本（BPMN 编辑器发布通道专用）。
     * <p>第九批：薄委托 {@code FlowableEngineService.deployEditorResource}，
     * {@code Deployment → String deploymentId} 类型收敛。五参原样转交：
     * deployment 的 name/key/category、资源名（调用方拼 {@code modelId + ".bpmn20.xml"}）、
     * BPMN 文本。与 {@link #deployProcess}（category=key、addInputStream、含诊断日志）
     * 刻意不同口径，不可互换。
     *
     * @param deploymentName deployment 名称
     * @param deploymentKey  deployment 键
     * @param category       deployment 分类（调用方已完成 Long→String 形态转换）
     * @param resourceName   资源名
     * @param bpmnXml        BPMN XML 文本
     * @return 部署 ID
     */
    String deployEditorResource(String deploymentName, String deploymentKey, String category,
                                String resourceName, String bpmnXml);

    /**
     * 按部署 ID 查最新版本的流程定义（key + version 投影）。
     * <p>第九批：薄委托 {@code FlowableEngineService.getLatestProcessDefinitionByDeploymentId}
     * （deploymentId + latestVersion + singleResult），
     * {@code ProcessDefinition → EngineDeployedDefinition} 类型收敛；
     * 查不到返回 null（与迁移前 {@code latest == null} 判断逐字等价）。
     *
     * @param deploymentId 部署 ID
     * @return 最新定义投影；未命中返回 null
     */
    org.flowengine.workflow.domain.model.definition.EngineDeployedDefinition findLatestDefinitionByDeploymentId(
            String deploymentId);

    // ==================== AD-002 第十批新增（Urge/ProcessTask 注入端口化，薄委托） ====================

    /**
     * 获取待办任务详细信息（按流程实例和用户）。
     * <p>第十批：薄委托 {@code FlowableEngineService.getPendingTasksByInstanceAndUser}，
     * 键集（taskId/taskName/assignee/createTime）由引擎侧承载，原样返回不做加工。
     * 与 {@link #getPendingTasksByInstanceId} 同源同键集，仅多 taskAssignee 过滤。
     *
     * @param processInstanceId 流程实例ID
     * @param userId            办理人用户ID
     * @return 待办任务信息列表
     */
    List<Map<String, Object>> getPendingTasksByInstanceAndUser(String processInstanceId, String userId);

    /**
     * 退回任务（引擎 complete + __back_reason 变量通道）。
     * <p>第十批：薄委托 {@code FlowableEngineService.backTask}，两参原样转交；
     * 任务不存在抛 {@code FlowableObjectNotFoundException}（文案「任务不存在: 」由引擎侧承载），
     * reason 为 null 时引擎侧兜底「退回」。与 {@link #rejectTask}（驳回意见通道）
     * 刻意不同口径，不可互换。
     *
     * @param taskId 任务ID
     * @param reason 退回原因（可空）
     */
    void backTask(String taskId, String reason);
}
