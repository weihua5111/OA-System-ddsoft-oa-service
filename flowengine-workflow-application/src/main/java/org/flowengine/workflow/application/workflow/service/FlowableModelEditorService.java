package org.flowengine.workflow.application.workflow.service;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.EngineDeployedDefinition;
import org.flowengine.workflow.domain.model.definition.Model;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.ModelRepository;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Flowable模型编辑器服务 - 对应 flowsvc 的 FlowableModelRestController
 * 提供Flowable在线编辑器所需的REST接口
 * 注意：Flowable 8.0 的模型编辑功能需要使用独立的 Modeler 应用，这里仅提供本地存储的模型管理
 */
@Service
@RequiredArgsConstructor
public class FlowableModelEditorService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FlowableModelEditorService.class);

    // 第九批端口化：ModelMapper/ProcInfoMapper/WorkflowModelMapper 直连换 domain 端口，
    // RepositoryService 引擎直连换 FlowableEngineGateway（部署/最新定义查询收敛为域投影），
    // 授权判定、条件赋值、版本比较编排与日志文案逐字保留。
    private final ModelRepository modelRepository;
    private final ObjectMapper objectMapper;
    private final FlowableEngineGateway flowableEngineGateway;
    private final ProcInfoRepository procInfoRepository;
    private final WorkflowModelRepository workflowModelRepository;

    /**
     * 模型级写授权。控制器上的功能权限注解只校验「能不能调用模型模块」，
     * 不校验「这个 modelId 是不是当前用户的」。保存/发布前统一调用，禁止登录用户之间
     * 互相改写、发布对方的流程模型。
     * <p>
     * 规则（fail-closed）：未登录直接拒绝；管理员（admin 角色或 userId=1）放行；
     * 模型创建人与当前登录人一致放行；创建人不可解析（如 "system" 或空）时仅管理员可写。
     * <p>
     * 修正比较口径：fe_wf_model.create_by 存的是登录标识
     * （Sa-Token 的 "sys_user:1" 形式，见 FlowModelApplicationService.resolveCurrentUserId），
     * 不是账号名。原实现拿 SecurityUtils.getUsername() 去比永远不相等，
     * 等于把创建者校验退化成"仅管理员可写"。改为双方统一折算成用户主键再比较，
     * 兼容 "sys_user:1" 与 "1" 两种写入形态。
     * <p>
     * 租户维度不在此处重复校验：fe_wf_model 不在 tenant.excludes 中，
     * MyBatis-Plus 的 TenantLineInnerInterceptor 已对本表的 select/update 注入
     * tenant_id 条件，跨租户在 SQL 层就取不到模型。
     */
    private void assertModelWritable(Model model) {
        Long currentUserId = currentUserIdOrNull();
        if (currentUserId == null) {
            throw new WorkflowBusinessException("未登录或登录态失效，无法操作模型");
        }
        if (SecurityUtils.isAdmin()) {
            return;
        }
        Long creatorId = parseUserId(model.getCreator());
        if (creatorId == null) {
            log.warn("模型创建人不可解析，拒绝非管理员写操作: modelId={}, createBy={}", model.getId(), model.getCreator());
            throw new WorkflowBusinessException("无权操作该模型");
        }
        if (!creatorId.equals(currentUserId)) {
            log.warn("模型写操作被拒绝（非创建人）: modelId={}, currentUserId={}, creatorId={}",
                    model.getId(), currentUserId, creatorId);
            throw new WorkflowBusinessException("无权操作该模型");
        }
    }

    /** 取当前登录用户主键；无登录态或解析失败时返回 null。 */
    private Long currentUserIdOrNull() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 把 create_by 的存储形态折算成用户主键。
     * 兼容 "sys_user:1"（登录标识）与 "1"（纯主键）两种写法；
     * "system"、空串等非数字形态返回 null，交由调用方按 fail-closed 处理。
     */
    private Long parseUserId(String creator) {
        if (creator == null || creator.isBlank()) {
            return null;
        }
        int separatorIndex = creator.lastIndexOf(':');
        String numericId = separatorIndex >= 0 ? creator.substring(separatorIndex + 1) : creator;
        try {
            return Long.valueOf(numericId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 获取模型编辑器JSON
     * 对应 flowsvc 的 GET /flowable/rest/models/{modelId}/editor/json
     *
     * @param modelId 数据库主键 id（前端 URL 里的 2065121192495153153 就是这个）
     */
    public ObjectNode getModelEditorJson(String modelId) {
        log.info("获取模型编辑器JSON: modelId={}", modelId);

        // 从本地存储获取（按主键 id 查；XML 路由 Long/String 两种入参）
        Model localModel = modelRepository.selectByModelId(modelId);
        if (localModel == null) {
            throw new WorkflowBusinessException("模型不存在: " + modelId);
        }

        ObjectNode modelNode = objectMapper.createObjectNode();
        modelNode.put("modelId", modelId);
        modelNode.put("name", localModel.getName());
        modelNode.put("key", localModel.getKey());
        modelNode.put("description", localModel.getDescription());

        String editorJson = localModel.getModelEditorJson();
        if (editorJson != null && !editorJson.isEmpty()) {
            try {
                ObjectNode editorNode = (ObjectNode) objectMapper.readTree(editorJson);
                modelNode.set("model", editorNode);
            } catch (Exception e) {
                log.error("解析模型编辑器JSON失败: {}", e.getMessage());
            }
        }

        return modelNode;
    }

    /**
     * 保存模型编辑器JSON (PUT方法)
     * 对应 flowsvc 的 PUT /flowable/rest/models/{modelId}/editor/json
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveModelEditorJsonPut(String modelId, Map<String, Object> editorJson) {
        log.info("保存模型编辑器JSON(PUT): modelId={}", modelId);

        try {
            // 保存到本地存储
            Model localModel = modelRepository.selectByModelId(modelId);
            if (localModel == null) {
                throw new WorkflowBusinessException("模型不存在: " + modelId);
            }
            assertModelWritable(localModel);

            // controller 直接传 Map<String,Object>，避免 Jackson 3.x 在 ObjectNode 上
            // 检测到 setAll(Map) vs setAll(ObjectNode) 冲突无法反序列化。
            String json = objectMapper.writeValueAsString(editorJson);
            localModel.setModelEditorJson(json);
            modelRepository.updateById(localModel);

            log.info("模型已保存到本地存储: {}", modelId);

        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                // 失败统一抛业务异常，不再返回 status=error 的成功信封，
                // 避免调用方按 HTTP 200 判定保存成功。
                throw wbe;
            } else {
                log.error("保存模型编辑器JSON失败: {}", e.getMessage(), e);
                // 保留 cause：原始异常（如授权拒绝、唯一键冲突）排查时要看得到堆栈，不能只留一句 message。
                throw new WorkflowBusinessException("保存模型失败: " + e.getMessage(), e);
            }
        }
    }

    /**
     * 保存模型编辑器JSON (POST方法，兼容旧编辑器)
     * 对应 flowsvc 的 POST /flowable/rest/models/{modelId}/editor/json
     */
    @Transactional(rollbackFor = Exception.class)
    public ObjectNode saveModelEditorJsonPost(String modelId, String jsonXml, String name, String key, String description) {
        log.info("保存模型编辑器JSON(POST): modelId={}", modelId);

        ObjectNode resultNode = objectMapper.createObjectNode();

        try {
            // 保存到本地存储
            Model localModel = modelRepository.selectByModelId(modelId);
            if (localModel == null) {
                throw new WorkflowBusinessException("模型不存在: " + modelId);
            }
            assertModelWritable(localModel);

            if (jsonXml != null && !jsonXml.isEmpty()) {
                localModel.setModelEditorJson(jsonXml);
            }
            if (name != null && !name.isEmpty()) {
                localModel.setName(name);
            }
            if (key != null && !key.isEmpty()) {
                localModel.setKey(key);
            }
            if (description != null) {
                localModel.setDescription(description);
            }
            modelRepository.updateById(localModel);

            resultNode.put("status", "success");
            resultNode.put("message", "模型已保存到本地存储");
            return resultNode;

        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                // 失败统一抛业务异常，不再返回 status=error 的
                // 成功信封，避免调用方按 HTTP 200 判定保存成功。
                throw wbe;
            } else {
                log.error("保存模型编辑器JSON失败: {}", e.getMessage(), e);
                throw new WorkflowBusinessException("保存模型失败: " + e.getMessage(), e);
            }
        }
    }

    /**
     * 发布模型
     * 对应 flowsvc 的 POST /flowable/rest/models/{modelId}/publish
     */
    @Transactional(rollbackFor = Exception.class)
    public ObjectNode publishModel(String modelId) {
        log.info("发布模型: modelId={}", modelId);

        ObjectNode resultNode = objectMapper.createObjectNode();

        try {
            // 1. 获取模型
            Model localModel = modelRepository.selectByModelId(modelId);
            if (localModel == null) {
                throw new WorkflowBusinessException("模型不存在: " + modelId);
            }
            // 发布同样需要模型级写授权。
            assertModelWritable(localModel);

            // 2. 获取模型编辑器JSON
            String editorJson = localModel.getModelEditorJson();
            if (editorJson == null || editorJson.isEmpty()) {
                throw new WorkflowBusinessException("模型编辑器JSON为空，无法发布");
            }

            // 3. 部署流程（第九批：引擎直连收进网关，部署链 name/key/category/addString
            //    逐字承接原直连块；category_id 已迁移为 bigint，而 Flowable 的
            //    Deployment.category 是字符串，这里只做一次形态转换）
            String depId = flowableEngineGateway.deployEditorResource(
                    localModel.getName(),
                    localModel.getKey(),
                    localModel.getCateid() != null ? String.valueOf(localModel.getCateid()) : "",
                    modelId + ".bpmn20.xml",
                    editorJson);

            // 发布到 Flowable 后，同步把版本号回写到业务表（fe_wf_proc_info、
            //   fe_wf_model），否则流程定义页（走 fe_wf_proc_info）、BPMN 编辑器顶部"当前版本"
            //   （走 fe_wf_model）显示的版本号都会比 Flowable 实际部署的旧，
            //   导致下次部署确认框错误地提示 "v2 → v3"，但其实已经部署到 v8。
            final String modelIdForSync = modelId;
            final String modelKeyForSync = localModel.getKey();
            syncVersionAfterDeploy(depId, modelIdForSync, modelKeyForSync);

            resultNode.put("status", "success");
            resultNode.put("message", "模型发布成功");
            return resultNode;

        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                // 发布失败不再包装成成功响应。
                throw wbe;
            } else {
                log.error("发布模型失败: {}", e.getMessage(), e);
                throw new WorkflowBusinessException("发布模型失败: " + e.getMessage(), e);
            }
        }
    }

    /**
     * 同步 Flowable 最新部署版本号到业务表
     *
     * <p>背景：publishModel() 是 BPMN 编辑器直连的发布入口，与 FlowModelApplicationService.deploy()
     * 不同，它只调 repositoryService.deploy()，不维护 fe_wf_proc_info / fe_wf_model 里的版本号，
     * 导致流程定义页（fe_wf_proc_info）和 BPMN 编辑器顶部"当前版本"（fe_wf_model）显示的版本
     * 落后于 Flowable 实际部署版本。这里在部署成功后把 Flowable 的最新版本号推到这两张表。
     *
     * <p>同步调用 + try/catch 包裹，失败不影响发布主流程。
     *
     * @param deploymentId  Flowable 的 deployment.id
     * @param currentModelId 当前编辑的 fe_wf_model.id（按主键定位）
     * @param modelKey       当前编辑的 fe_wf_model.model_key（用于 fe_wf_proc_info.latest=1 行定位）
     */
    private void syncVersionAfterDeploy(String deploymentId, String currentModelId, String modelKey) {
        try {
            // 1) 取 Flowable 最新版本号（第九批：引擎查询收敛为域投影，key/version 消费不变）
            EngineDeployedDefinition latest = flowableEngineGateway.findLatestDefinitionByDeploymentId(deploymentId);
            if (latest == null) {
                log.warn("[syncVersionAfterDeploy] 未找到 Flowable 最新部署: deploymentId={}", deploymentId);
                return;
            }
            Integer flowableVersion = latest.version();

            // 2) 同步 fe_wf_proc_info（流程定义页读这张表）
            String procInfoKey = modelKey != null ? modelKey : latest.key();
            if (procInfoKey != null) {
                ProcInfo latestProcInfo = procInfoRepository.findLatestByKey(procInfoKey);
                if (latestProcInfo == null) {
                    log.warn("[syncVersionAfterDeploy] ProcInfoPO.latest 为空: modelKey={}", procInfoKey);
                } else {
                    Integer procInfoVersion = latestProcInfo.getVersion();
                    if (procInfoVersion == null || procInfoVersion < flowableVersion) {
                        latestProcInfo.setVersion(flowableVersion);
                        latestProcInfo.setProcVersion(flowableVersion);
                        procInfoRepository.updateById(latestProcInfo);
                        log.info("[syncVersionAfterDeploy] fe_wf_proc_info 同步: modelKey={}, version: {} -> {}",
                                procInfoKey, procInfoVersion, flowableVersion);
                    }
                }
            }

            // 3) 同步 fe_wf_model（BPMN 编辑器顶部"当前版本"读这张表）
            //    按当前编辑行的 model.id 定位（modelKey 不唯一，按主键定位更稳）。
            if (currentModelId != null) {
                try {
                    Long currentId = Long.parseLong(currentModelId);
                    WorkflowModel modelPo = workflowModelRepository.findById(currentId).orElse(null);
                    if (modelPo == null) {
                        log.warn("[syncVersionAfterDeploy] WorkflowModelPO 不存在: id={}", currentId);
                    } else {
                        Integer modelVersion = modelPo.getVersion();
                        // fe_wf_model.version 与 fe_wf_model.proc_version 同步推
                        if (modelVersion == null || modelVersion < flowableVersion) {
                            modelPo.setVersion(flowableVersion);
                            modelPo.setProcVersion(flowableVersion);
                            // 先把同 model_key 下其他 latest_version=true 的行翻成 false，
                            //   再把当前行置 true，确保同 key 下 latest_version 唯一
                            int cleared = workflowModelRepository.clearLatestVersion(
                                    modelPo.getModelKey(), currentId);
                            if (cleared > 0) {
                                log.info("[syncVersionAfterDeploy] 清旧 latest_version: modelKey={}, expectId={}, cleared={}",
                                        modelPo.getModelKey(), currentId, cleared);
                            }
                            // 标记最新版本（这样列表查询时按 is_latest_version / latest_version=true 能命中）
                            modelPo.setLatestVersion(true);
                            workflowModelRepository.update(modelPo);
                            log.info("[syncVersionAfterDeploy] fe_wf_model 同步: id={}, version: {} -> {}",
                                    currentId, modelVersion, flowableVersion);
                        }
                    }
                } catch (NumberFormatException nfe) {
                    log.warn("[syncVersionAfterDeploy] modelId 非 Long: {}", currentModelId);
                }
            }
        } catch (Exception e) {
            log.warn("[syncVersionAfterDeploy] 同步失败，不影响发布主流程: deploymentId={}, err={}",
                    deploymentId, e.getMessage());
        }
    }
}
