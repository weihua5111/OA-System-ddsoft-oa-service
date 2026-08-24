package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribePO;

import java.util.List;

/**
 * 流程订阅Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface WfSubscribeMapper extends BaseMapper<WfSubscribePO> {

    /**
     * 根据用户ID查询订阅列表
     */
    List<WfSubscribePO> selectByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID和状态查询订阅
     */
    List<WfSubscribePO> selectByUserIdAndStatus(
            @Param("userId") String userId,
            @Param("status") String status);

    /**
     * 根据流程实例ID查询订阅列表
     */
    List<WfSubscribePO> selectByInstId(
            @Param("instId") String instId,
            @Param("status") String status);

    /**
     * 根据流程Key查询订阅列表
     */
    List<WfSubscribePO> selectByProcKey(
            @Param("procKey") String procKey,
            @Param("status") String status);

    /**
     * 查询用户订阅的特定目标
     */
    WfSubscribePO selectByUserAndTarget(
            @Param("userId") String userId,
            @Param("subscribeType") String subscribeType,
            @Param("procKey") String procKey,
            @Param("instId") String instId,
            @Param("status") String status);

    /**
     * 根据订阅ID查询
     */
    WfSubscribePO selectBySubscribeId(@Param("subscribeId") String subscribeId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有订阅记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_subscribe WHERE proc_key = #{procKey}")
    int deleteByProcKey(@Param("procKey") String procKey);

    /**
     * 物理删除：根据 instId 删除该实例所有订阅记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_subscribe WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);
}
