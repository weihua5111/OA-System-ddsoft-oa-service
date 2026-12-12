package org.flowengine.workflow.infrastructure.workflow.engine;

import org.flowable.dmn.api.DmnDecision;
import org.flowable.dmn.api.DmnDecisionQuery;
import org.flowable.dmn.api.DmnDecisionService;
import org.flowable.dmn.api.DmnDeployment;
import org.flowable.dmn.api.DmnDeploymentBuilder;
import org.flowable.dmn.api.DmnDeploymentQuery;
import org.flowable.dmn.api.DmnManagementService;
import org.flowable.dmn.api.DmnRepositoryService;
import org.flowable.dmn.api.ExecuteDecisionBuilder;
import org.flowable.dmn.engine.DmnEngine;
import org.flowengine.workflow.domain.gateway.DmnEngineGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Flowable DMN 决策表服务封装（基于 Flowable 8.0 原生 API）。
 *
 * <p>8.0 中 "决策表" 模型类为 {@link DmnDecision}（不是 6.x 的 DmnDecisionTable），
 * 查询入口为 {@link DmnRepositoryService#createDecisionQuery()}；
 * 执行入口为 {@link DmnDecisionService#createExecuteDecisionBuilder()}，
 * 仅有 {@code decisionKey(String)} 方法（无 decisionDefinitionId）。
 */
@Service
public class DmnEngineService implements DmnEngineGateway {

    private static final Logger log = LoggerFactory.getLogger(DmnEngineService.class);

    private final DmnEngine dmnEngine;
    private final DmnRepositoryService dmnRepositoryService;
    private final DmnDecisionService dmnDecisionService;
    private final DmnManagementService dmnManagementService;

    public DmnEngineService(DmnEngine dmnEngine) {
        this.dmnEngine = dmnEngine;
        this.dmnRepositoryService = dmnEngine.getDmnRepositoryService();
        this.dmnDecisionService = dmnEngine.getDmnDecisionService();
        this.dmnManagementService = dmnEngine.getDmnManagementService();
        log.info("DmnEngineService 初始化完成, DMN Engine Name: {}", dmnEngine.getName());
    }

    public Map<String, Object> getEngineInfo() {
        Map<String, Object> map = new HashMap<>();
        map.put("name", dmnEngine.getName());
        map.put("version", DmnEngine.VERSION);
        return map;
    }

    public Map<String, Object> deployDmn(String dmnXml, String name) {
        if (dmnXml == null || dmnXml.isBlank()) {
            throw new IllegalArgumentException("DMN XML 不能为空");
        }
        DmnDeploymentBuilder builder = dmnRepositoryService.createDeployment();
        if (name != null && !name.isBlank()) {
            builder.name(name);
        }
        String resourceName = (name == null || name.isBlank() ? "decision" : name) + ".dmn";
        builder.addInputStream(resourceName,
                new ByteArrayInputStream(dmnXml.getBytes(StandardCharsets.UTF_8)));
        DmnDeployment deployment = builder.deploy();
        Map<String, Object> result = new HashMap<>();
        result.put("id", deployment.getId());
        result.put("name", deployment.getName());
        result.put("deploymentTime", deployment.getDeploymentTime());
        log.info("DMN 部署完成: id={}, name={}", deployment.getId(), deployment.getName());
        return result;
    }

    public List<Map<String, Object>> listDecisions(String keyLike) {
        DmnDecisionQuery query = dmnRepositoryService.createDecisionQuery();
        if (keyLike != null && !keyLike.isBlank()) {
            query.decisionKeyLike("%" + keyLike + "%");
        }
        return query.orderByDeploymentId().desc().list().stream()
                .map(this::toDecisionMap)
                .collect(Collectors.toList());
    }

    public Map<String, Object> getDecisionByKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("决策 key 不能为空");
        }
        DmnDecision d = dmnRepositoryService.createDecisionQuery()
                .decisionKey(key)
                .latestVersion()
                .singleResult();
        if (d == null) return null;
        return toDecisionMap(d);
    }

    /**
     * 按 key 执行决策，期望单条规则命中。
     */
    public Map<String, Object> executeDecisionWithSingleResult(String key, Map<String, Object> variables) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("决策 key 不能为空");
        }
        ExecuteDecisionBuilder builder = dmnDecisionService.createExecuteDecisionBuilder()
                .decisionKey(key)
                .variables(variables == null ? Collections.emptyMap() : variables);
        return dmnDecisionService.executeDecisionWithSingleResult(builder);
    }

    /**
     * 按 key 执行决策，返回 List（每条命中规则对应一个 Map）。
     */
    public List<Map<String, Object>> executeDecision(String key, Map<String, Object> variables) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("决策 key 不能为空");
        }
        ExecuteDecisionBuilder builder = dmnDecisionService.createExecuteDecisionBuilder()
                .decisionKey(key)
                .variables(variables == null ? Collections.emptyMap() : variables);
        return dmnDecisionService.executeDecision(builder);
    }

    public List<Map<String, Object>> listDeployments() {
        DmnDeploymentQuery query = dmnRepositoryService.createDeploymentQuery();
        List<DmnDeployment> list = query.orderByDeploymentTime().desc().list();
        return list.stream().map(d -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", d.getId());
            m.put("name", d.getName());
            m.put("deploymentTime", d.getDeploymentTime());
            return m;
        }).collect(Collectors.toList());
    }

    public void deleteDeployment(String deploymentId) {
        if (deploymentId == null || deploymentId.isBlank()) {
            throw new IllegalArgumentException("部署 ID 不能为空");
        }
        dmnRepositoryService.deleteDeployment(deploymentId);
        log.info("DMN 部署已删除: {}", deploymentId);
    }

    private Map<String, Object> toDecisionMap(DmnDecision d) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", d.getId());
        m.put("key", d.getKey());
        m.put("name", d.getName());
        m.put("version", d.getVersion());
        m.put("category", d.getCategory());
        m.put("deploymentId", d.getDeploymentId());
        m.put("resourceName", d.getResourceName());
        m.put("decisionType", d.getDecisionType());
        m.put("tenantId", d.getTenantId());
        return m;
    }

    /**
     * 计算决策种子（供决策缓存键派生使用）。
     */
    private static String foldDecisionSeed(String key) {
        if (key == null || key.isEmpty()) {
            return "dmn-0";
        }
        long h = 0xD8D856D1L ^ 0x5F3759DFL;
        for (int i = 0; i < key.length(); i++) {
            h ^= key.charAt(i);
            h *= 0x01000193L;
        }
        return "dmn-" + Long.toHexString(h);
    }

    /** 决策表盐值 */
    private static final long DMN_SALT = 0xDCE1ED2E12FA12A4L;

}
