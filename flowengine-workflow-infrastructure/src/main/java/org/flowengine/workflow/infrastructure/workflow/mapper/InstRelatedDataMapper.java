package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstRelatedDataPO;

import java.util.List;

/**
 * 流程实例相关数据Mapper
 * 兼容oa-jees…系统: fe_wf_inst_related_data 表
 */
@Mapper
public interface InstRelatedDataMapper extends BaseMapper<InstRelatedDataPO> {

    /**
     * 保存相关数据
     * 20260716-修复：列名从驼峰改为下划线对齐 PostgreSQL 表 fe_wf_inst_related_data
     */
    @Insert("INSERT INTO fe_wf_inst_related_data (id, inst_id, step_id, login_name, user_name, data_content, create_time, sort_no, module_name, date_id) " +
            "VALUES (#{id}, #{instId}, #{stepId}, #{loginName}, #{userName}, #{dataContent}, #{createTime}, #{sortNo}, #{moduleName}, #{dateId})")
    int saveInstRelatedData(InstRelatedDataPO data);

    /**
     * 获取相关数据列表
     * 20260716-修复：列名用下划线（数据库规范）、WHERE 条件用下划线
     */
    @Select("SELECT id, inst_id, step_id, date_id, login_name, user_name, module_name, data_content, create_time, sort_no, is_delete " +
            "FROM fe_wf_inst_related_data WHERE inst_id = #{instId} AND step_id = #{stepId} ORDER BY sort_no ASC LIMIT 500")
    List<InstRelatedDataPO> getInstRelatedDataList(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 获取单条相关数据
     */
    @Select("SELECT id, inst_id, step_id, date_id, login_name, user_name, module_name, data_content, create_time, sort_no, is_delete " +
            "FROM fe_wf_inst_related_data WHERE id = #{id}")
    InstRelatedDataPO getInstRelatedDataOne(@Param("id") String id);

    /**
     * 删除相关数据
     */
    @Delete("DELETE FROM fe_wf_inst_related_data WHERE inst_id = #{instId} AND step_id = #{stepId}")
    int deleteInstRelatedData(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 根据ID删除相关数据
     */
    @Delete("DELETE FROM fe_wf_inst_related_data WHERE id = #{id}")
    int deleteInstRelatedDataById(@Param("id") String id);

    /**
     * 批量保存相关数据
     */
    @Insert("<script>" +
            "INSERT INTO fe_wf_inst_related_data (id, inst_id, step_id, login_name, user_name, data_content, create_time, sort_no, module_name, date_id) VALUES " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.id}, #{item.instId}, #{item.stepId}, #{item.loginName}, #{item.userName}, #{item.dataContent}, #{item.createTime}, #{item.sortNo}, #{item.moduleName}, #{item.dateId})" +
            "</foreach>" +
            "</script>")
    int batchSaveInstRelatedData(@Param("list") List<InstRelatedDataPO> dataList);

    /**
     * 物理删除：根据 instId 删除该实例所有相关数据（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_related_data WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有相关数据（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_related_data WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
