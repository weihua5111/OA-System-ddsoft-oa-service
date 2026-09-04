package org.flowengine.admin.domain.model.meeting.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingPersonEntity;

import java.util.List;
import java.util.Optional;

/**
 * 会议参与人仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义会议参与人的数据访问接口
 */
public interface OaMeetingPersonRepository {

    /**
     * 根据ID查询参与人
     * 
     * @param id 参与人ID
     * @return 参与人实体
     */
    Optional<OaMeetingPersonEntity> findById(String id);

    /**
     * 根据会议ID查询参与人列表
     * 
     * @param meetingId 会议ID
     * @return 参与人列表
     */
    List<OaMeetingPersonEntity> findByMeetingId(String meetingId);

    /**
     * 根据会议ID和用户ID查询参与人
     * 
     * @param meetingId 会议ID
     * @param userId 用户ID
     * @return 参与人实体
     */
    Optional<OaMeetingPersonEntity> findByMeetingIdAndUserId(String meetingId, Long userId);

    /**
     * 保存参与人
     * 
     * @param entity 参与人实体
     * @return 保存后的ID
     */
    String save(OaMeetingPersonEntity entity);

    /**
     * 更新参与人
     * 
     * @param entity 参与人实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingPersonEntity entity);

    /**
     * 根据ID删除参与人
     * 
     * @param id 参与人ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据会议ID删除所有参与人
     * 
     * @param meetingId 会议ID
     * @return 是否删除成功
     */
    boolean deleteByMeetingId(String meetingId);

    /**
     * 统计会议参与人数
     * 
     * @param meetingId 会议ID
     * @return 参与人数
     */
    Long countByMeetingId(String meetingId);
}
