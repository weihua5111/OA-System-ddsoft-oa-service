package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;

import java.time.LocalDateTime;

/**
 * 流程定义 Mapper 接口
 *
 * <p>20260724-扩展（ADR-0010 流程定义版本化快照）：
 * <ul>
 *   <li>新增 selectMaxVersionByKey / countActiveInstancesByVersion / selectActiveByKeyAndVersion</li>
 *   <li>新增 updateInstanceCount / softDelete / restore 等管理方法</li>
 *   <li>原有方法全部保留</li>
 * </ul>
 */
@Mapper
public interface ProcessDefinitionMapper extends BaseMapper<ProcessDefinitionPO> {

    /**
     * 根据 Key 查询流程定义（最新版本）
     */
    ProcessDefinitionPO selectByDefinitionKey(@Param("definitionKey") String definitionKey);

    /**
     * 根据 Key 和版本查询流程定义
     */
    ProcessDefinitionPO selectByKeyAndVersion(@Param("definitionKey") String definitionKey,
                                              @Param("version") Integer version);

    /**
     * 查询最新版本的流程定义
     */
    ProcessDefinitionPO selectLatestByKey(@Param("definitionKey") String definitionKey);

    /**
     * 根据分类 ID 查询流程定义列表
     */
    java.util.List<ProcessDefinitionPO> selectByCategoryId(@Param("categoryId") String categoryId);

    /**
     * 查询所有激活的流程定义
     */
    java.util.List<ProcessDefinitionPO> selectAllActive();

    /**
     * 更新流程定义状态
     */
    int updateSuspensionState(@Param("id") Long id, @Param("suspensionState") Integer suspensionState);

    // ==================== 20260724 新增（ADR-0010 流程定义版本化快照）====================

    /**
     * 查询指定 model_key 下最大的 version 号（仅查未删除记录）。
     * <p>用于发布时计算下一个 version 号。
     *
     * @param modelKey 流程模型 key
     * @return 最大 version；无记录返回 null
     */
    @Select("SELECT MAX(version) FROM fe_wf_process_definition " +
            "WHERE model_key = #{modelKey} AND (del_flag = 0 OR del_flag IS NULL)")
    Integer selectMaxVersionByKey(@Param("modelKey") String modelKey);

    /**
     * 统计引用了指定 model_key + version 的"运行中"实例数（status IN (1,2)）。
     * <p>用于删除校验。
     *
     * @param modelKey 流程模型 key
     * @param version  版本号
     * @return 运行中实例数（>=0）
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE proc_key = #{modelKey} " +
            "  AND proc_version = #{version} " +
            "  AND status IN (1, 2) " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    long countActiveInstancesByVersion(@Param("modelKey") String modelKey,
                                       @Param("version") Integer version);

    /**
     * 统计引用了指定 model_key 的运行中实例数（status IN (1,2)），不限 version。
     * <p>用于删除 model 时的兜底校验。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE proc_key = #{modelKey} " +
            "  AND status IN (1, 2) " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    long countActiveInstancesByModelKey(@Param("modelKey") String modelKey);

    /**
     * 统计引用了指定 model_key 的历史实例数（任意 status）。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE proc_key = #{modelKey} " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    long countAllInstancesByModelKey(@Param("modelKey") String modelKey);

    /**
     * 更新引用此 version 的实例数缓存。
     */
    @Update("UPDATE fe_wf_process_definition SET instance_count = #{count}, update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id}")
    int updateInstanceCount(@Param("id") Long id, @Param("count") Integer count);

    /**
     * 软删除：标记 del_flag = 1。
     * <p>业务层需先校验 instance_count = 0 才允许调用。
     */
    @Update("UPDATE fe_wf_process_definition SET del_flag = 1, update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    int softDelete(@Param("id") Long id);

    /**
     * 恢复软删除的版本：del_flag = 0。
     */
    @Update("UPDATE fe_wf_process_definition SET del_flag = 0, update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id}")
    int restore(@Param("id") Long id);

    /**
     * 查询某 model_key 下所有历史 version（含已删除），按 version 倒序。
     */
    java.util.List<ProcessDefinitionPO> selectAllVersionsByKey(@Param("modelKey") String modelKey);

    /**
     * 按 deployment_id 反查（用于部署后回填 deployment_id 时校验）。
     */
    @Select("SELECT * FROM fe_wf_process_definition WHERE deployment_id = #{deploymentId} LIMIT 1")
    ProcessDefinitionPO selectByDeploymentId(@Param("deploymentId") String deploymentId);
}
