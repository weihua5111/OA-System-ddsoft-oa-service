package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.im.infrastructure.persistence.po.ImMessageStatePO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * P0-1: 消息状态Mapper
 * <p>
 * 消息状态的数据访问层，使用MyBatis-Plus和注解映射
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Mapper
public interface ImMessageStateMapper extends BaseMapper<ImMessageStatePO> {

    /**
     * 根据消息ID查询所有状态历史（按时间正序）
     */
    @Select("SELECT * FROM im_message_state WHERE msg_id = #{msgId} ORDER BY state_time ASC")
    List<ImMessageStatePO> selectByMsgId(@Param("msgId") String msgId);

    /**
     * 根据消息ID查询最新状态
     */
    @Select("SELECT * FROM im_message_state WHERE msg_id = #{msgId} ORDER BY state_time DESC LIMIT 1")
    ImMessageStatePO selectLatestByMsgId(@Param("msgId") String msgId);

    /**
     * 根据消息ID和状态类型查询状态
     */
    @Select("SELECT * FROM im_message_state WHERE msg_id = #{msgId} AND state = #{state} ORDER BY state_time ASC")
    List<ImMessageStatePO> selectByMsgIdAndState(@Param("msgId") String msgId, @Param("state") String state);

    /**
     * 根据用户ID查询最近的状态记录（按时间倒序）
     */
    @Select("SELECT * FROM im_message_state WHERE user_id = #{userId} ORDER BY state_time DESC LIMIT #{limit}")
    List<ImMessageStatePO> selectRecentByUserId(@Param("userId") Long userId, @Param("limit") int limit);

    /**
     * 根据设备ID查询最近的状态记录（按时间倒序）
     */
    @Select("SELECT * FROM im_message_state WHERE device_id = #{deviceId} ORDER BY state_time DESC LIMIT #{limit}")
    List<ImMessageStatePO> selectRecentByDeviceId(@Param("deviceId") String deviceId, @Param("limit") int limit);

    /**
     * 根据实例ID查询最近的状态记录（按时间倒序）
     */
    @Select("SELECT * FROM im_message_state WHERE instance_id = #{instanceId} ORDER BY state_time DESC LIMIT #{limit}")
    List<ImMessageStatePO> selectRecentByInstanceId(@Param("instanceId") String instanceId, @Param("limit") int limit);

    /**
     * 删除指定消息的所有状态记录
     */
    @Delete("DELETE FROM im_message_state WHERE msg_id = #{msgId}")
    int deleteByMsgId(@Param("msgId") String msgId);

    /**
     * 删除指定时间之前的状态记录（用于定期清理）
     */
    @Delete("DELETE FROM im_message_state WHERE state_time < #{beforeTime}")
    int deleteBeforeTime(@Param("beforeTime") LocalDateTime beforeTime);

    /**
     * 统计指定状态的消息数量
     */
    @Select("SELECT COUNT(*) FROM im_message_state WHERE state = #{state}")
    long countByState(@Param("state") String state);
}
