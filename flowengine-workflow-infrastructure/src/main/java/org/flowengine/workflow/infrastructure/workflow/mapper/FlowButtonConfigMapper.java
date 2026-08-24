package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Result;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowButtonConfigPO;
import java.util.List;

/**
 * 流程按钮配置Mapper
 * 继承BaseMapper，支持MyBatis-Plus单表操作
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface FlowButtonConfigMapper extends BaseMapper<FlowButtonConfigPO> {

    /**
     * 根据流程定义ID查询按钮配置列表
     *
     * @param definitionId 流程定义ID
     * @return 按钮配置列表
     */
    @Select("SELECT * FROM fe_wf_button_config WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    @Results({
        @Result(property = "id", column = "id"),
        @Result(property = "buttonId", column = "button_id"),
        @Result(property = "definitionId", column = "definition_id"),
        @Result(property = "stepId", column = "step_id"),
        @Result(property = "procId", column = "proc_id"),
        @Result(property = "buttonType", column = "button_type"),
        @Result(property = "buttonCode", column = "button_code"),
        @Result(property = "buttonName", column = "button_name"),
        @Result(property = "buttonIcon", column = "button_icon"),
        @Result(property = "buttonColor", column = "button_color"),
        @Result(property = "buttonAction", column = "button_action"),
        @Result(property = "actionParams", column = "action_params"),
        @Result(property = "isVisible", column = "is_visible"),
        @Result(property = "isEnabled", column = "is_enabled"),
        @Result(property = "sortOrder", column = "sort_order"),
        @Result(property = "createBy", column = "create_by"),
        @Result(property = "createTime", column = "create_time"),
        @Result(property = "updateBy", column = "update_by"),
        @Result(property = "updateTime", column = "update_time"),
        @Result(property = "delFlag", column = "del_flag"),
        @Result(property = "remark", column = "remark"),
        @Result(property = "config", column = "config")
    })
    List<FlowButtonConfigPO> selectByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据流程定义ID查询单个按钮配置
     *
     * @param definitionId 流程定义ID
     * @return 按钮配置
     */
    @Select("SELECT * FROM fe_wf_button_config WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    FlowButtonConfigPO selectOneByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据步骤ID查询按钮配置列表
     *
     * @param stepId 步骤ID
     * @return 按钮配置列表
     */
    @Select("SELECT * FROM fe_wf_button_config WHERE step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    List<FlowButtonConfigPO> selectByStepId(@Param("stepId") Long stepId);

    /**
     * 根据按钮ID查询按钮配置
     *
     * @param buttonId 按钮ID
     * @return 按钮配置
     */
    @Select("SELECT * FROM fe_wf_button_config WHERE button_id = #{buttonId} AND (del_flag = 0 OR del_flag IS NULL)")
    FlowButtonConfigPO selectByButtonId(@Param("buttonId") Long buttonId);

    /**
     * 根据流程实例ID查询按钮配置列表
     *
     * @param procId 流程实例ID
     * @return 按钮配置列表
     */
    @Select("SELECT * FROM fe_wf_button_config WHERE proc_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    List<FlowButtonConfigPO> selectByProcId(@Param("procId") String procId);

    /**
     * 根据按钮编码查询按钮配置
     *
     * @param buttonCode 按钮编码
     * @param definitionId 流程定义ID
     * @return 按钮配置
     */
    @Select("SELECT * FROM fe_wf_button_config WHERE button_code = #{buttonCode} AND definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL)")
    FlowButtonConfigPO selectByButtonCode(@Param("buttonCode") String buttonCode, @Param("definitionId") String definitionId);

    /**
     * 根据按钮类型查询按钮配置列表
     *
     * @param buttonType  按钮类型
     * @param definitionId 流程定义ID
     * @return 按钮配置列表
     */
    @Select("SELECT * FROM fe_wf_button_config WHERE button_type = #{buttonType} AND definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    List<FlowButtonConfigPO> selectByButtonType(@Param("buttonType") String buttonType, @Param("definitionId") String definitionId);

    /**
     * 统计流程定义下的按钮数量
     *
     * @param definitionId 流程定义ID
     * @return 按钮数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_button_config WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL)")
    int countByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据流程定义ID查询可见的按钮列表
     *
     * @param definitionId 流程定义ID
     * @return 可见按钮配置列表
     */
    @Select("SELECT * FROM fe_wf_button_config WHERE definition_id = #{definitionId} AND is_visible = 1 AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC")
    List<FlowButtonConfigPO> selectVisibleByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据主键ID编辑删除按钮配置
     *
     * @param id        主键ID
     * @param updateBy  更新人
     * @return 影响行数
     */
    @Update("UPDATE fe_wf_button_config SET del_flag = 1, update_by = #{updateBy}, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int deleteById(@Param("id") Long id, @Param("updateBy") String updateBy);

    /**
     * 根据流程定义ID批量删除按钮配置（软删除）
     */
    @Update("UPDATE fe_wf_button_config SET del_flag = 1, update_by = #{updateBy}, update_time = CURRENT_TIMESTAMP WHERE definition_id = #{definitionId}")
    int deleteByDefinitionId(@Param("definitionId") String definitionId, @Param("updateBy") String updateBy);

    /**
     * 物理删除：根据流程定义ID（definition_id）删除按钮配置（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_button_config WHERE definition_id = #{definitionId}")
    int deletePhysicallyByDefinitionId(@Param("definitionId") String definitionId);
}