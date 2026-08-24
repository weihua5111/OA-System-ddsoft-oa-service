package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowQuickOpinionPO;
import java.util.List;

/**
 * 快捷意见Mapper
 */
@Mapper
public interface WorkflowQuickOpinionMapper extends BaseMapper<WorkflowQuickOpinionPO> {

    @Select("SELECT * FROM fe_workflow_quick_opinion WHERE user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC, create_time DESC")
    List<WorkflowQuickOpinionPO> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT * FROM fe_workflow_quick_opinion WHERE user_id = #{userId} AND group_id = #{groupId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC, create_time DESC")
    List<WorkflowQuickOpinionPO> selectByUserIdAndGroupId(@Param("userId") Long userId, @Param("groupId") Long groupId);

    @Select("SELECT * FROM fe_workflow_quick_opinion WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    WorkflowQuickOpinionPO selectById(@Param("id") Long id);
}
