package org.flowengine.workai.domain.port;

import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.AclRule;
import org.flowengine.workai.domain.model.ai.AiModels.Agent;
import org.flowengine.workai.domain.model.ai.AiModels.AgentVersion;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilitySetting;
import org.flowengine.workai.domain.model.ai.AiModels.Model;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.model.ai.AiModels.Provider;
import org.flowengine.workai.domain.model.ai.AiModels.ProviderWithKey;

/** 模型、智能体、能力配置与权限的持久化端口（按租户隔离）。 */
public interface AiModelAgentRepository {

    // ---- 厂商 ----
    List<Provider> listProviders(String tenantId);

    Provider findProvider(String tenantId, Long id);

    ProviderWithKey findProviderWithKey(String tenantId, Long id);

    /** apiKeyPlain 为明文（基础设施层负责加密落库）；null/空串表示保持原密钥不变 */
    Provider insertProvider(String tenantId, Long userId, Provider p, String apiKeyPlain);

    int updateProvider(String tenantId, Long userId, Provider p, String apiKeyPlain);

    int deleteProvider(String tenantId, Long id, Long userId);

    int countModelsByProvider(String tenantId, Long providerId);

    // ---- 模型 ----
    List<Model> listModels(String tenantId, Long providerId, String modelType);

    List<ModelConnection> listConnections(String tenantId, Long providerId, String modelType, boolean enabledOnly);

    ModelConnection findConnection(String tenantId, Long modelId);

    ModelConnection findDefaultConnection(String tenantId, String modelType);

    Model insertModel(String tenantId, Long userId, Model m);

    int updateModel(String tenantId, Long userId, Model m);

    int deleteModel(String tenantId, Long id, Long userId);

    int clearDefaultModel(String tenantId, Long keepId, String modelType);

    // ---- 智能体 ----
    List<Agent> listAgents(String tenantId, String keyword);

    Agent findAgent(String tenantId, Long id);

    Agent findAgentByCode(String tenantId, String code);

    Agent insertAgent(String tenantId, Long userId, Agent a);

    int updateAgent(String tenantId, Long userId, Agent a);

    int updateAgentPublished(String tenantId, Long userId, Long agentId, int versionNo, Long versionId);

    int updateAgentStatus(String tenantId, Long userId, Long agentId, String status);

    int deleteAgent(String tenantId, Long id, Long userId);

    AgentVersion insertAgentVersion(String tenantId, Long userId, Long agentId, int versionNo, String snapshotJson,
                                    String publishNote);

    List<AgentVersion> listAgentVersions(String tenantId, Long agentId);

    Map<Long, Integer> countAgentVersionsByAgent(String tenantId);

    AgentVersion findAgentVersion(String tenantId, Long id);

    AgentVersion findAgentVersionByNo(String tenantId, Long agentId, int versionNo);

    // ---- 能力设置 / ACL ----
    List<CapabilitySetting> listCapabilitySettings(String tenantId);

    void upsertCapabilitySetting(String tenantId, Long userId, CapabilitySetting setting);

    List<AclRule> listAclRules(String tenantId);

    AclRule findAclRule(String tenantId, Long id);

    AclRule insertAclRule(String tenantId, Long userId, AclRule rule);

    int updateAclRule(String tenantId, Long userId, AclRule rule);

    int deleteAclRule(String tenantId, Long id, Long userId);

    List<Long> listRoleIds(Long userId);

    List<Long> listPostIds(Long userId);

    Long findUserDeptId(Long userId);

    /** 按用户 ID 解析租户内活跃用户（过滤禁用/删除用户） */
    List<Long> findActiveUserIdsByIds(String tenantId, List<Long> ids);

    /** 按用户名/昵称解析租户内活跃用户 ID（工作流审批人配置使用） */
    List<Long> findActiveUserIdsByNames(String tenantId, List<String> names);

    /** 按角色 ID 或角色名称解析租户内活跃用户 ID */
    List<Long> findActiveUserIdsByRoleKeys(String tenantId, List<String> keys);

    /** 按岗位 ID 或岗位名称解析租户内活跃用户 ID */
    List<Long> findActiveUserIdsByPostKeys(String tenantId, List<String> keys);

    List<Map<String, Object>> listAclSubjectOptions(String tenantId, String subjectType);
}

