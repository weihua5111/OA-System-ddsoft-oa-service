package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStampPO;
import java.util.List;

/**
 * 印章Mapper
 */
@Mapper
public interface WorkflowStampMapper extends BaseMapper<WorkflowStampPO> {

    @Select("SELECT * FROM fe_workflow_stamp WHERE user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY is_default DESC, create_time DESC")
    List<WorkflowStampPO> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT * FROM fe_workflow_stamp WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    WorkflowStampPO selectById(@Param("id") Long id);

    @Select("SELECT * FROM fe_workflow_stamp WHERE user_id = #{userId} AND is_default = true AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    WorkflowStampPO selectDefaultByUserId(@Param("userId") Long userId);

    @Update("UPDATE fe_workflow_stamp SET is_default = false WHERE user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL)")
    void clearDefaultByUserId(@Param("userId") Long userId);

    @Update("UPDATE fe_workflow_stamp SET is_default = true, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int setDefault(@Param("id") Long id);
}
