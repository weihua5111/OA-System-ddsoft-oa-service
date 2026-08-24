package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImMonitoringOperationPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * IM监控操作 Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface ImMonitoringOperationMapper extends BaseMapper<ImMonitoringOperationPO> {

    /**
     * 根据用户ID查询监控列表
     */
    List<ImMonitoringOperationPO> selectByUserId(@Param("userId") String userId);

    /**
     * 查询监控关系是否存在
     */
    int countByUserIdAndTargetUserId(@Param("userId") String userId, @Param("targetUserId") String targetUserId);

    /**
     * 删除监控关系
     */
    int deleteByUserIdAndTargetUserId(@Param("userId") String userId, @Param("targetUserId") String targetUserId);

    /**
     * 清理过期监控记录
     */
    int deleteExpiredMonitors(@Param("expireTime") LocalDateTime expireTime);
}
