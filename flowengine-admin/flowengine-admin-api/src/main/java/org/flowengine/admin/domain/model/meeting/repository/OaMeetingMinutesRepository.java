package org.flowengine.admin.domain.model.meeting.repository;

import org.flowengine.admin.domain.model.meeting.entity.OaMeetingMinutesEntity;

import java.util.List;
import java.util.Optional;

/**
 * 会议纪要仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义会议纪要的数据访问接口
 */
public interface OaMeetingMinutesRepository {

    /**
     * 根据ID查询会议纪要
     * 
     * @param id 会议纪要ID
     * @return 会议纪要实体
     */
    Optional<OaMeetingMinutesEntity> findById(String id);

    /**
     * 根据会议ID查询会议纪要列表
     * 
     * @param meetingId 会议ID
     * @return 会议纪要列表
     */
    List<OaMeetingMinutesEntity> findByMeetingId(String meetingId);

    /**
     * 保存会议纪要
     * 
     * @param entity 会议纪要实体
     * @return 保存后的ID
     */
    String save(OaMeetingMinutesEntity entity);

    /**
     * 更新会议纪要
     * 
     * @param entity 会议纪要实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingMinutesEntity entity);

    /**
     * 根据ID删除会议纪要
     * 
     * @param id 会议纪要ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);
}
