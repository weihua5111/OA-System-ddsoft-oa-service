package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowQuickOpinionGroupPO;
import java.util.List;

/**
 * 快捷意见分组Mapper
 */
@Mapper
public interface WorkflowQuickOpinionGroupMapper extends BaseMapper<WorkflowQuickOpinionGroupPO> {

    @Select("SELECT * FROM fe_workflow_quick_opinion_group WHERE user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_order ASC, create_time DESC")
    List<WorkflowQuickOpinionGroupPO> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT * FROM fe_workflow_quick_opinion_group WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    WorkflowQuickOpinionGroupPO selectById(@Param("id") Long id);
}
