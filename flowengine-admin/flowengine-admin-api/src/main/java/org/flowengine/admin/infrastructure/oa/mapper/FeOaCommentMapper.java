package org.flowengine.admin.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.oa.entity.FeOaCommentEntity;

/**
 * OA评论Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaCommentMapper extends BaseMapper<FeOaCommentEntity> {

    /**
     * 根据任务ID查询评论列表
     */
    java.util.List<FeOaCommentEntity> selectByTaskId(@Param("taskId") String taskId);
}
