package org.flowengine.workflow.domain.gateway;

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
 * @author ChenWeihua
 * @since JDK 25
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
}
