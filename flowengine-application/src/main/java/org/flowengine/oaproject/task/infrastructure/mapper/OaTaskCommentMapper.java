package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.oaproject.task.infrastructure.persistence.OaTaskCommentPO;

import java.util.List;

/**
 * OA任务评论Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskCommentMapper extends BaseMapper<OaTaskCommentPO> {

    List<OaTaskCommentPO> selectByTaskId(@Param("taskId") Long taskId);

    Long countByTaskId(@Param("taskId") Long taskId);

    List<OaTaskCommentPO> selectTreeByTaskId(@Param("taskId") Long taskId);
}
