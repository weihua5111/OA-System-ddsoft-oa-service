package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO;

import java.util.List;

/**
 * 订阅通知Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface WfSubscribeNotifyMapper extends BaseMapper<WfSubscribeNotifyPO> {

    /**
     * 根据用户ID查询未读通知
     */
    List<WfSubscribeNotifyPO> selectUnreadByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID分页查询通知
     */
    List<WfSubscribeNotifyPO> selectByUserId(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 根据流程实例ID查询通知
     */
    List<WfSubscribeNotifyPO> selectByInstId(@Param("instId") String instId);

    /**
     * 标记通知为已读
     */
    int markAsRead(@Param("notifyId") String notifyId);

    /**
     * 标记用户所有通知为已读
     */
    int markAllAsReadByUserId(@Param("userId") String userId);

    /**
     * 统计用户未读通知数量
     */
    int countUnreadByUserId(@Param("userId") String userId);

    /**
     * 根据订阅ID查询通知
     */
    List<WfSubscribeNotifyPO> selectBySubscribeId(@Param("subscribeId") String subscribeId);

    /**
     * 物理删除：根据 instId 删除该实例所有通知记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_subscribe_notify WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有通知记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_subscribe_notify WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
