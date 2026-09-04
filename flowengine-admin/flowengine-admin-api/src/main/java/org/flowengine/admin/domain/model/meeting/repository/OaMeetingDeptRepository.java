package org.flowengine.admin.domain.model.meeting.repository;

import org.flowengine.admin.domain.model.meeting.entity.OaMeetingDeptEntity;

import java.util.List;
import java.util.Optional;

/**
 * 会议参与部门仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义会议参与部门的数据访问接口
 */
public interface OaMeetingDeptRepository {

    /**
     * 根据ID查询参与部门
     * 
     * @param id 参与部门ID
     * @return 参与部门实体
     */
    Optional<OaMeetingDeptEntity> findById(String id);

    /**
     * 根据会议ID查询参与部门列表
     * 
     * @param meetingId 会议ID
     * @return 参与部门列表
     */
    List<OaMeetingDeptEntity> findByMeetingId(String meetingId);

    /**
     * 保存参与部门
     * 
     * @param entity 参与部门实体
     * @return 保存后的ID
     */
    String save(OaMeetingDeptEntity entity);

    /**
     * 更新参与部门
     * 
     * @param entity 参与部门实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingDeptEntity entity);

    /**
     * 根据ID删除参与部门
     * 
     * @param id 参与部门ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据会议ID删除所有参与部门
     * 
     * @param meetingId 会议ID
     * @return 是否删除成功
     */
    boolean deleteByMeetingId(String meetingId);
}
