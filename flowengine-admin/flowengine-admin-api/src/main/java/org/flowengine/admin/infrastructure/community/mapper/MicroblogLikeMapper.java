package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.community.entity.MicroblogLikeEntity;

/**
 * 微博点赞Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface MicroblogLikeMapper extends BaseMapper<MicroblogLikeEntity> {

    /**
     * 检查是否已点赞
     */
    MicroblogLikeEntity selectByMicroblogIdAndUserId(@Param("microblogId") Long microblogId, @Param("userId") Long userId);
}
