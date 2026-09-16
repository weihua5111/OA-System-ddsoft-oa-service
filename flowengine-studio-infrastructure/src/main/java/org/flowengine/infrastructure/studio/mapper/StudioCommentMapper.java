package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioComment;

/**
 * Studio 评论 Mapper
 *
 * @author chenweihua
 */
@Mapper
public interface StudioCommentMapper extends BaseMapper<StudioComment> {
}
