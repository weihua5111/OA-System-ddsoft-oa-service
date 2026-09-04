package org.flowengine.admin.domain.model.meeting.repository;

import org.flowengine.admin.domain.model.meeting.entity.OaMeetingAgendaEntity;

import java.util.List;
import java.util.Optional;

/**
 * 会议议程仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义会议议程的数据访问接口
 */
public interface OaMeetingAgendaRepository {

    /**
     * 根据ID查询议程
     * 
     * @param id 议程ID
     * @return 议程实体
     */
    Optional<OaMeetingAgendaEntity> findById(String id);

    /**
     * 根据会议ID查询议程列表
     * 
     * @param meetingId 会议ID
     * @return 议程列表
     */
    List<OaMeetingAgendaEntity> findByMeetingId(String meetingId);

    /**
     * 保存议程
     * 
     * @param entity 议程实体
     * @return 保存后的ID
     */
    String save(OaMeetingAgendaEntity entity);

    /**
     * 更新议程
     * 
     * @param entity 议程实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingAgendaEntity entity);

    /**
     * 根据ID删除议程
     * 
     * @param id 议程ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据会议ID删除所有议程
     * 
     * @param meetingId 会议ID
     * @return 是否删除成功
     */
    boolean deleteByMeetingId(String meetingId);
}
