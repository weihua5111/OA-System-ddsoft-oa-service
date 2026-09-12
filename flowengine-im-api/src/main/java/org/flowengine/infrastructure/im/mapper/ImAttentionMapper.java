package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImAttentionUserPO;

import java.util.List;

/**
 * 关注用户数据表Mapper接口
 */
@Mapper
public interface ImAttentionMapper extends BaseMapper<ImAttentionUserPO> {

    List<ImAttentionUserPO> selectByFromId(@Param("fromId") String fromId);

    List<ImAttentionUserPO> selectByToUserId(@Param("toUserId") String toUserId);

    List<String> selectMutualAttentionUserIds(@Param("userId") String userId);

    long countByAttention(@Param("fromId") String fromId, @Param("toUserId") String toUserId);
}
