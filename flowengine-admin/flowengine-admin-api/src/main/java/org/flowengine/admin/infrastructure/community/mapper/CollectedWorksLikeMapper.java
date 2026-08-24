package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksLikeEntity;

/**
 * 作品集点赞Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface CollectedWorksLikeMapper extends BaseMapper<CollectedWorksLikeEntity> {

    /**
     * 检查是否已点赞
     */
    CollectedWorksLikeEntity selectByWorksIdAndUserId(@Param("worksId") Long worksId, @Param("userId") Long userId);
}
