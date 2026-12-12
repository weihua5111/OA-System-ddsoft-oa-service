package org.flowengine.workflow.domain.gateway;

import java.util.List;
import java.util.Map;

/**
 * Flowable DMN 决策引擎网关（domain 端口，wfapi1 M3 api 层瘦身）。
 *
 * <p><b>为什么存在</b>：{@code DmnController} 此前直接注入 infrastructure 模块的
 * {@code DmnEngineService}，是 M3 workflow 的同域反向边来源之一。本接口把控制器
 * 实际调用到的 8 个引擎动作提升为 domain 端口，实现类只加 implements、实现体零改动
 * （cm1 幂等端口化同口径），Spring 注入的仍是同一 Bean 实例。
 *
 * <p><b>方法集取调用方实际用到的最小子集</b>：返回值全部是 Map/List/String 等
 * 通用语义类型，无 Flowable 框架类型漏进 domain。异常不吞：引擎抛什么就往上抛什么，
 * IllegalArgumentException 原文透传 / RuntimeException 前缀文案由控制器承载。
 */
public interface DmnEngineGateway {

    /** 获取 DMN 引擎信息（健康检查），键集由引擎侧承载。 */
    Map<String, Object> getEngineInfo();

    /** 部署 DMN 决策表，返回部署结果（键集由引擎侧承载）。 */
    Map<String, Object> deployDmn(String dmnXml, String name);

    /** 查询已部署决策列表（按 key 模糊匹配，keyLike 可空）。 */
    List<Map<String, Object>> listDecisions(String keyLike);

    /** 按 key 获取最新版本决策，不存在返回 null。 */
    Map<String, Object> getDecisionByKey(String key);

    /** 执行决策（期望单条规则命中，返回 Map）。 */
    Map<String, Object> executeDecisionWithSingleResult(String key, Map<String, Object> variables);

    /** 执行决策（返回 List，每条规则对应一个 Map）。 */
    List<Map<String, Object>> executeDecision(String key, Map<String, Object> variables);

    /** 查询所有 DMN 部署。 */
    List<Map<String, Object>> listDeployments();

    /** 删除 DMN 部署。 */
    void deleteDeployment(String deploymentId);
}