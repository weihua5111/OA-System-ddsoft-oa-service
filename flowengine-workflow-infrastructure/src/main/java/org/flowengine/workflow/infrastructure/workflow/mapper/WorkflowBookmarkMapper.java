package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowBookmarkPO;
import java.util.List;

/**
 * 书签Mapper
 */
@Mapper
public interface WorkflowBookmarkMapper extends BaseMapper<WorkflowBookmarkPO> {

    /**
     * 根据用户ID查询书签
     */
    @Select("SELECT * FROM fe_workflow_bookmark WHERE user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowBookmarkPO> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据实例ID和用户ID查询书签
     */
    @Select("SELECT * FROM fe_workflow_bookmark WHERE inst_id = #{instId} AND user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowBookmarkPO> selectByInstIdAndUserId(@Param("instId") String instId, @Param("userId") Long userId);

    /**
     * 根据ID查询书签
     */
    @Select("SELECT * FROM fe_workflow_bookmark WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    WorkflowBookmarkPO selectById(@Param("id") Long id);

    /**
     * 检查书签是否存在
     */
    @Select("SELECT COUNT(*) FROM fe_workflow_bookmark WHERE user_id = #{userId} AND inst_id = #{instId} AND proc_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL)")
    int countByUserAndTarget(@Param("userId") Long userId, @Param("instId") String instId, @Param("procId") String procId);
}
