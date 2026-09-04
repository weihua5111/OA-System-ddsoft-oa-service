package org.flowengine.admin.domain.model.meeting.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.meeting.vo.MeetingLogVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingLogEntity;

import java.util.List;
import java.util.Optional;

/**
 * 会议日志仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义会议日志的数据访问接口
 */
public interface OaMeetingLogRepository {

    /**
     * 根据ID查询日志
     *
     * @param id 日志ID
     * @return 日志实体
     */
    Optional<OaMeetingLogEntity> findById(String id);

    /**
     * 根据会议ID查询日志列表
     *
     * @param meetingId 会议ID
     * @return 日志列表
     */
    List<OaMeetingLogEntity> findByTableId(String tableId);

    /**
     * 分页查询会议日志
     *
     * @param page 分页对象
     * @param tableId 表ID
     * @return 分页结果
     */
    IPage<MeetingLogVO> selectMeetingLogPage(com.baomidou.mybatisplus.extension.plugins.pagination.Page<MeetingLogVO> page, String tableId);

    /**
     * 保存日志
     *
     * @param entity 日志实体
     * @return 保存后的ID
     */
    String save(OaMeetingLogEntity entity);

    /**
     * 更新日志
     *
     * @param entity 日志实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingLogEntity entity);

    /**
     * 根据ID删除日志
     *
     * @param id 日志ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);
}
