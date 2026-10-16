package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.TimingSubmitRule;

import java.util.List;
import java.util.Optional;

/**
 * 定时提交规则仓储接口（DDD 端口）
 * 封装 fe_wf_timing_submit_rule 表操作
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface TimingSubmitRuleRepository {

    /**
     * 按 definition_id + proc_version 查询单条未删除记录
     * 2026-10-16：配置按版本隔离，同一流程定义的不同版本各有一条
     */
    Optional<TimingSubmitRule> findByDefinitionId(String definitionId, Integer procVersion);

    /**
     * 按 model_key（或 model.id 字符串）查询所有定时规则
     * 2026-10-16：不过滤版本，返回该 model_key 下全部版本的配置
     *
     * @deprecated 表按版本隔离后，一个 definition_id 下会并存多个版本的行。
     * 本方法会把所有版本混在一起返回，调用方几乎都需要改用
     * {@link #findByModelKey(String, Integer)}。保留仅为兼容，勿在新代码中使用。
     */
    @Deprecated
    List<TimingSubmitRule> findByModelKey(String modelKeyOrModelId);

    /**
     * 按 model_key（或 model.id 字符串）+ 版本号查询定时规则
     * 2026-10-16：步骤设置页对同一个 definitionId 按不同 procVersion 分别保存，
     * 跨版本取数必须用这个方法，否则会把别的版本的配置一起读出来。
     *
     * @param modelKeyOrModelId 流程模型 key 或 model.id（字符串形式）
     * @param procVersion 流程定义版本号
     */
    List<TimingSubmitRule> findByModelKey(String modelKeyOrModelId, Integer procVersion);

    /**
     * 保存（新增），回填主键
     */
    TimingSubmitRule save(TimingSubmitRule rule);

    /**
     * 按主键更新
     */
    int update(TimingSubmitRule rule);

    /**
     * 按 definition_id + proc_version 逻辑删除
     */
    int deleteByDefinitionId(String definitionId, Integer procVersion);

    /**
     * 查询所有已启用的定时规则
     */
    List<TimingSubmitRule> findAllEnabled();
}
