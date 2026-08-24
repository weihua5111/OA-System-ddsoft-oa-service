package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.CommentPO;
import java.util.List;

/**
 * 评论Mapper
 */
@Mapper
public interface CommentMapper extends BaseMapper<CommentPO> {

    List<CommentPO> selectByInstId(@Param("instId") String instId);

    List<CommentPO> selectByPid(@Param("pid") String pid);

    List<CommentPO> selectMainCommentsByInstId(@Param("instId") String instId);
}
