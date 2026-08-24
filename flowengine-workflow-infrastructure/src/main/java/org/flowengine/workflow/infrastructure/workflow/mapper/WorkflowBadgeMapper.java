package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowBadgePO;
import java.util.List;

/**
 * 角标Mapper
 */
@Mapper
public interface WorkflowBadgeMapper extends BaseMapper<WorkflowBadgePO> {

    @Select("SELECT * FROM fe_workflow_badge WHERE proc_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    WorkflowBadgePO selectByProcId(@Param("procId") String procId);

    @Select("SELECT * FROM fe_workflow_badge WHERE user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL)")
    List<WorkflowBadgePO> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT proc_id, SUM(total_count) as total_count FROM fe_workflow_badge WHERE user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) GROUP BY proc_id")
    List<WorkflowBadgePO> selectGroupByProcId(@Param("userId") Long userId);

    @Update("UPDATE fe_workflow_badge SET todo_count = #{todoCount}, done_count = #{doneCount}, cc_count = #{ccCount}, total_count = #{totalCount}, update_time = CURRENT_TIMESTAMP WHERE proc_id = #{procId} AND user_id = #{userId}")
    int updateBadge(@Param("procId") String procId, @Param("userId") Long userId, @Param("todoCount") Integer todoCount, @Param("doneCount") Integer doneCount, @Param("ccCount") Integer ccCount, @Param("totalCount") Integer totalCount);

    @Select("SELECT SUM(total_count) FROM fe_workflow_badge WHERE user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL)")
    Long selectTotalCountByUserId(@Param("userId") Long userId);

    /**
     * 物理删除：根据 procId 删除该流程所有角标数据（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_workflow_badge WHERE proc_id = #{procId}")
    int deleteByProcId(@Param("procId") String procId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有角标数据（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_workflow_badge WHERE proc_id IN (SELECT proc_id FROM fe_wf_proc_info WHERE key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
