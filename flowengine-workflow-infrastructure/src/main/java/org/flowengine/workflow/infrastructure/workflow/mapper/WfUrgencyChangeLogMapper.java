package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgencyChangeLogPO;

import java.util.List;

/**
 * 紧急程度变更日志Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface WfUrgencyChangeLogMapper extends BaseMapper<WfUrgencyChangeLogPO> {

    /**
     * 根据实例ID查询变更日志
     */
    List<WfUrgencyChangeLogPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据用户ID查询变更日志
     */
    List<WfUrgencyChangeLogPO> selectByUserId(@Param("userId") String userId);

    /**
     * 查询实例最近的变更日志
     */
    List<WfUrgencyChangeLogPO> selectRecentByInstId(@Param("instId") String instId, @Param("limit") int limit);
}
