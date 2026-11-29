package org.flowengine.admin.domain.model.meeting.repository;

import org.flowengine.admin.domain.model.meeting.entity.OaMeetingMinutesAgendaEntity;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 会议纪要议程仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义会议纪要议程的数据访问接口
 */
public interface OaMeetingMinutesAgendaRepository {

    /**
     * 根据ID查询纪要议程
     * 
     * @param id 纪要议程ID
     * @return 纪要议程实体
     */
    Optional<OaMeetingMinutesAgendaEntity> findById(String id);

    /**
     * 根据纪要ID查询议程列表
     * 
     * @param minutesId 纪要ID
     * @return 议程列表
     */
    List<OaMeetingMinutesAgendaEntity> findByMinutesId(String minutesId);

    /**
     * 批量按纪要 ID 查询议程（20261129 P1：消除列表页 N+1）。
     *
     * @param minutesIds 纪要 ID 集合
     * @return 议程列表，按纪要 ID 与 id 升序
     */
    List<OaMeetingMinutesAgendaEntity> findByMinutesIds(Collection<String> minutesIds);

    /**
     * 保存纪要议程
     * 
     * @param entity 纪要议程实体
     * @return 保存后的ID
     */
    String save(OaMeetingMinutesAgendaEntity entity);

    /**
     * 更新纪要议程
     * 
     * @param entity 纪要议程实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingMinutesAgendaEntity entity);

    /**
     * 根据ID删除纪要议程
     * 
     * @param id 纪要议程ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据纪要ID删除所有议程
     * 
     * @param minutesId 纪要ID
     * @return 是否删除成功
     */
    boolean deleteByMinutesId(String minutesId);
}
