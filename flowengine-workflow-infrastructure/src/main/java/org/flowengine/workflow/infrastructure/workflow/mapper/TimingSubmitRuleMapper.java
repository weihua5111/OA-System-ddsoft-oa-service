package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitRulePO;

import java.util.List;

/**
 * 定时提交规则配置 Mapper
 * 用于查询和管理流程模型的定时提交规则配置
 *
 * @author 陈伟华
 * @since 2026-07-14
 */
@Mapper
public interface TimingSubmitRuleMapper extends BaseMapper<TimingSubmitRulePO> {

    /**
     * 根据流程定义ID + 版本号查询定时规则配置
     * 2026-10-16：配置按版本隔离，必须带上 proc_version 命中唯一一条
     *
     * @param definitionId 流程定义ID
     * @param procVersion 流程定义版本号
     * @return 定时规则配置
     */
    @Select("SELECT * FROM fe_wf_timing_submit_rule " +
            "WHERE definition_id = #{definitionId} " +
            "AND proc_version = #{procVersion} " +
            "AND del_flag = 0")
    TimingSubmitRulePO selectByDefinitionId(@Param("definitionId") String definitionId,
                                            @Param("procVersion") Integer procVersion);

    /**
     * 查询所有已启用的定时规则配置
     * 用于调度器扫描可执行的定时规则
     *
     * @return 已启用的定时规则配置列表
     */
    @Select("SELECT * FROM fe_wf_timing_submit_rule " +
            "WHERE enabled = 1 " +
            "AND del_flag = 0")
    List<TimingSubmitRulePO> selectAllEnabled();

    /**
     * 根据流程定义ID + 版本号删除配置（逻辑删除）
     * 2026-10-16：只删该版本，不影响同一流程定义的其他版本
     *
     * @param definitionId 流程定义ID
     * @param procVersion 流程定义版本号
     * @return 删除的行数
     */
    @Update("UPDATE fe_wf_timing_submit_rule " +
            "SET del_flag = 1, update_time = CURRENT_TIMESTAMP " +
            "WHERE definition_id = #{definitionId} " +
            "AND proc_version = #{procVersion} " +
            "AND del_flag = 0")
    int deleteByDefinitionId(@Param("definitionId") String definitionId,
                             @Param("procVersion") Integer procVersion);

    // ==================== 20260724 新增（ADR-0010 流程定义版本化快照）====================

    /**
     * 按 model_key（兼容 fe_wf_model.id 字符串形式）查询定时规则。
     * <p>fe_wf_timing_submit_rule.definition_id 实际存的是 model_key 或 model.id。
     *      为兼容两种用法，这里直接按字符串匹配。
     *
     * <p>2026-10-16：表加了 proc_version 后，同一 model_key 下每个版本各有一行，
     *      本方法不过滤版本，返回的是全部版本的规则（按 id 升序）。
     *      现有调用方（发布快照、运行时兜底查询）依赖该签名，暂不改动。
     *
     * @param modelKeyOrModelId 流程模型 key 或 model.id（字符串形式）
     * @return 该流程下所有定时规则（每版本 0-1 条）
     */
    @Select("SELECT * FROM fe_wf_timing_submit_rule " +
            "WHERE definition_id = #{modelKeyOrModelId} " +
            "  AND del_flag = 0 " +
            "ORDER BY id ASC")
    List<TimingSubmitRulePO> selectByModelKey(@Param("modelKeyOrModelId") String modelKeyOrModelId);

    /**
     * 按 model_key + 版本号查询定时规则（只返回该版本）。
     * <p>2026-10-16：步骤设置页对同一个 definitionId 会按不同 procVersion 分别保存，
     * 因此一个 definition_id 下会同时存在多个版本的行。发布快照与运行时兜底查询
     * 都必须限定版本，否则会把 V1 的规则折进 V8 的快照、或让运行中的实例读到别的版本配置。
     *
     * @param modelKeyOrModelId 流程模型 key 或 model.id（字符串形式）
     * @param procVersion 流程定义版本号
     * @return 该版本下的定时规则（唯一索引保证最多 1 条）
     */
    @Select("SELECT * FROM fe_wf_timing_submit_rule " +
            "WHERE definition_id = #{modelKeyOrModelId} " +
            "  AND proc_version = #{procVersion} " +
            "  AND del_flag = 0 " +
            "ORDER BY id ASC")
    List<TimingSubmitRulePO> selectByModelKeyAndVersion(@Param("modelKeyOrModelId") String modelKeyOrModelId,
                                                       @Param("procVersion") Integer procVersion);
}
