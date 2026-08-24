package org.flowengine.workflow.application.workflow.service;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.mapper.ModelMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ModelPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.ProcessDefinition;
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

    private final ModelMapper modelMapper;
    private final ObjectMapper objectMapper;
    private final RepositoryService repositoryService;
    private final ProcInfoMapper procInfoMapper;
    private final WorkflowModelMapper workflowModelMapper;

    /**
     * 获取模型编辑器JSON
     * 对应 flowsvc 的 GET /flowable/rest/models/{modelId}/editor/json
     *
     * @param modelId 数据库主键 id（前端 URL 里的 2065121192495153153 就是这个）
     */
    public ObjectNode getModelEditorJson(String modelId) {
        log.info("获取模型编辑器JSON: modelId={}", modelId);

        // 从本地存储获取（按主键 id 查；XML 路由 Long/String 两种入参）
        ModelPO localModel = modelMapper.selectByModelId(modelId);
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
            ModelPO localModel = modelMapper.selectByModelId(modelId);
            if (localModel == null) {
                throw new WorkflowBusinessException("模型不存在: " + modelId);
            }

            // controller 直接传 Map<String,Object>，避免 Jackson 3.x 在 ObjectNode 上
            // 检测到 setAll(Map) vs setAll(ObjectNode) 冲突无法反序列化。
            String json = objectMapper.writeValueAsString(editorJson);
            localModel.setModelEditorJson(json);
            modelMapper.updateById(localModel);

            log.info("模型已保存到本地存储: {}", modelId);

        } catch (Exception e) {
            log.error("保存模型编辑器JSON失败: {}", e.getMessage(), e);
            throw new WorkflowBusinessException("保存模型失败: " + e.getMessage());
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
            ModelPO localModel = modelMapper.selectByModelId(modelId);
            if (localModel == null) {
                throw new WorkflowBusinessException("模型不存在: " + modelId);
            }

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
            modelMapper.updateById(localModel);

            resultNode.put("status", "success");
            resultNode.put("message", "模型已保存到本地存储");
            return resultNode;

        } catch (Exception e) {
            log.error("保存模型编辑器JSON失败: {}", e.getMessage(), e);
            resultNode.put("status", "error");
            resultNode.put("message", "保存模型失败: " + e.getMessage());
            return resultNode;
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
            ModelPO localModel = modelMapper.selectByModelId(modelId);
            if (localModel == null) {
                throw new WorkflowBusinessException("模型不存在: " + modelId);
            }

            // 2. 获取模型编辑器JSON
            String editorJson = localModel.getModelEditorJson();
            if (editorJson == null || editorJson.isEmpty()) {
                throw new WorkflowBusinessException("模型编辑器JSON为空，无法发布");
            }

            // 3. 部署流程
            org.flowable.engine.repository.Deployment deployment = repositoryService.createDeployment()
                    .name(localModel.getName())
                    .key(localModel.getKey())
                    .category(localModel.getCateid() != null ? localModel.getCateid() : "")
                    .addString(modelId + ".bpmn20.xml", editorJson)
                    .deploy();

            // 20260801-bug-fix：发布到 Flowable 后，同步把版本号回写到业务表（fe_wf_proc_info、
            //   fe_wf_model），否则流程定义页（走 fe_wf_proc_info）、BPMN 编辑器顶部"当前版本"
            //   （走 fe_wf_model）显示的版本号都会比 Flowable 实际部署的旧，
            //   导致下次部署确认框错误地提示 "v2 → v3"，但其实已经部署到 v8。
            final String depId = deployment.getId();
            final String modelIdForSync = modelId;
            final String modelKeyForSync = localModel.getKey();
            syncVersionAfterDeploy(depId, modelIdForSync, modelKeyForSync);

            resultNode.put("status", "success");
            resultNode.put("message", "模型发布成功");
            return resultNode;

        } catch (Exception e) {
            log.error("发布模型失败: {}", e.getMessage(), e);
            resultNode.put("status", "error");
            resultNode.put("message", "发布模型失败: " + e.getMessage());
            return resultNode;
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
            // 1) 取 Flowable 最新版本号
            ProcessDefinition latest = repositoryService.createProcessDefinitionQuery()
                    .deploymentId(deploymentId)
                    .latestVersion()
                    .singleResult();
            if (latest == null) {
                log.warn("[syncVersionAfterDeploy] 未找到 Flowable 最新部署: deploymentId={}", deploymentId);
                return;
            }
            Integer flowableVersion = latest.getVersion();

            // 2) 同步 fe_wf_proc_info（流程定义页读这张表）
            String procInfoKey = modelKey != null ? modelKey : latest.getKey();
            if (procInfoKey != null) {
                ProcInfoPO latestProcInfo = procInfoMapper.selectLatestByKey(procInfoKey);
                if (latestProcInfo == null) {
                    log.warn("[syncVersionAfterDeploy] ProcInfoPO.latest 为空: modelKey={}", procInfoKey);
                } else {
                    Integer procInfoVersion = latestProcInfo.getVersion();
                    if (procInfoVersion == null || procInfoVersion < flowableVersion) {
                        latestProcInfo.setVersion(flowableVersion);
                        latestProcInfo.setProcVersion(flowableVersion);
                        procInfoMapper.updateById(latestProcInfo);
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
                    WorkflowModelPO modelPo = workflowModelMapper.selectById(currentId);
                    if (modelPo == null) {
                        log.warn("[syncVersionAfterDeploy] WorkflowModelPO 不存在: id={}", currentId);
                    } else {
                        Integer modelVersion = modelPo.getVersion();
                        // fe_wf_model.version 与 fe_wf_model.proc_version 同步推
                        if (modelVersion == null || modelVersion < flowableVersion) {
                            modelPo.setVersion(flowableVersion);
                            modelPo.setProcVersion(flowableVersion);
                            // 20260801-bug-fix：先把同 model_key 下其他 latest_version=true 的行翻成 false，
                            //   再把当前行置 true，确保同 key 下 latest_version 唯一
                            int cleared = workflowModelMapper.clearLatestVersion(
                                    modelPo.getKey(), currentId);
                            if (cleared > 0) {
                                log.info("[syncVersionAfterDeploy] 清旧 latest_version: modelKey={}, expectId={}, cleared={}",
                                        modelPo.getKey(), currentId, cleared);
                            }
                            // 标记最新版本（这样列表查询时按 is_latest_version / latest_version=true 能命中）
                            modelPo.setLatestVersion(true);
                            workflowModelMapper.updateById(modelPo);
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
