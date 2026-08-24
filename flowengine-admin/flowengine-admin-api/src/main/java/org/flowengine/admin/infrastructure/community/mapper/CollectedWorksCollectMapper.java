package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksCollectEntity;

/**
 * 作品集收藏Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface CollectedWorksCollectMapper extends BaseMapper<CollectedWorksCollectEntity> {

    /**
     * 检查是否已收藏
     */
    CollectedWorksCollectEntity selectByWorksIdAndUserId(@Param("worksId") Long worksId, @Param("userId") Long userId);
}
