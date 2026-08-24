package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImAutoWelcomeLogPO;

/**
 * ImAutoWelcomeLogMapper - Auto Welcome Message Log Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface ImAutoWelcomeLogMapper extends BaseMapper<ImAutoWelcomeLogPO> {

    /**
     * Count sent welcome messages for user
     */
    Long countByUserIdAndWelcomeId(@Param("userId") Long userId, @Param("welcomeId") String welcomeId);

    /**
     * Count total sent welcome messages for user
     */
    Long countByUserId(@Param("userId") Long userId);
}
