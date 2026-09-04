package org.flowengine.admin.domain.model.meeting.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.meeting.dto.MeetingQueryDTO;
import org.flowengine.admin.application.meeting.vo.MeetingStatisticsVO;
import org.flowengine.admin.application.meeting.vo.MeetingVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingEntity;

import java.util.List;
import java.util.Optional;

/**
 * 会议仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义会议的数据访问接口
 */
public interface OaMeetingRepository {

    /**
     * 根据ID查询会议
     * 
     * @param id 会议ID
     * @return 会议实体
     */
    Optional<OaMeetingEntity> findById(String id);

    /**
     * 根据会议室ID查询会议列表
     * 
     * @param roomId 会议室ID
     * @return 会议列表
     */
    List<OaMeetingEntity> findByRoomId(String roomId);

    /**
     * 保存会议
     * 
     * @param entity 会议实体
     * @return 保存后的ID
     */
    String save(OaMeetingEntity entity);

    /**
     * 更新会议
     * 
     * @param entity 会议实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingEntity entity);

    /**
     * 根据ID删除会议
     * 
     * @param id 会议ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 分页查询会议
     * 
     * @param page 分页对象
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<MeetingVO> selectMeetingPage(Page<MeetingVO> page, MeetingQueryDTO dto);

    /**
     * 统计会议状态
     * 
     * @return 状态统计列表
     */
    List<MeetingStatisticsVO.StatusCount> selectMeetingStatistics();
}
