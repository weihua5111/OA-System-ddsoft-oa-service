package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectLikePO;

/**
 * OA项目点赞Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaProjectLikeMapper extends BaseMapper<FeOaProjectLikePO> {

    /**
     * 检查用户是否已点赞
     */
    int countByProjectIdAndUserId(@Param("projectId") String projectId, @Param("userId") String userId);

    /**
     * 删除点赞记录
     */
    int deleteByProjectIdAndUserId(@Param("projectId") String projectId, @Param("userId") String userId);
}
