package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.FlowHallConfig;

import java.util.Optional;

/**
 * 流程「使用帮助」配置仓储端口。
 *
 * 依赖：FlowHallConfig
 * 被依赖：FlowHallConfigApplicationService（只允许依赖本接口）
 * 约束：实现落在 infrastructure，租户过滤由 MyBatis 拦截器统一追加，接口不出现 tenantId 参数
 *
 * 20261104-chenweihua
 *
 * 方法刻意只有四个：这份配置按 definitionId 整体读写，
 * 既没有分页列表需求，也没有按区块取片段的场景，多定义一个方法就多一处要维护的 SQL。
 */
public interface FlowHallConfigRepository {

    /**
     * 取某流程的用户配置；库里没有该行时返回 empty，
     * 由调用方决定「回落到默认配置」的语义。
     */
    Optional<FlowHallConfig> findByDefinitionId(String definitionId);

    /** 新增配置，返回带主键的实体 */
    FlowHallConfig save(FlowHallConfig config);

    /** 按主键整行更新配置 */
    FlowHallConfig update(FlowHallConfig config);

    /** 逻辑删除某流程的配置（删除后前端回到默认配置） */
    void deleteByDefinitionId(String definitionId);
}
