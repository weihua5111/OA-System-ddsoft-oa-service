package org.flowengine.admin.domain.model.meeting.repository;

import org.flowengine.admin.domain.model.meeting.entity.OaMeetingDeptPersonEntity;

import java.util.List;
import java.util.Optional;

/**
 * 会议部门人员仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义会议部门人员的数据访问接口
 */
public interface OaMeetingDeptPersonRepository {

    /**
     * 根据ID查询部门人员
     * 
     * @param id 部门人员ID
     * @return 部门人员实体
     */
    Optional<OaMeetingDeptPersonEntity> findById(String id);

    /**
     * 根据会议ID查询部门人员列表
     * 
     * @param meetingId 会议ID
     * @return 部门人员列表
     */
    List<OaMeetingDeptPersonEntity> findByMeetingId(String meetingId);

    /**
     * 保存部门人员
     * 
     * @param entity 部门人员实体
     * @return 保存后的ID
     */
    String save(OaMeetingDeptPersonEntity entity);

    /**
     * 更新部门人员
     * 
     * @param entity 部门人员实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingDeptPersonEntity entity);

    /**
     * 根据ID删除部门人员
     * 
     * @param id 部门人员ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据会议ID删除所有部门人员
     * 
     * @param meetingId 会议ID
     * @return 是否删除成功
     */
    boolean deleteByMeetingId(String meetingId);
}
