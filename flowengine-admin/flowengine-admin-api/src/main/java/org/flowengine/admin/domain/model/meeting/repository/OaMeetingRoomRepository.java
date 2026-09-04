package org.flowengine.admin.domain.model.meeting.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.meeting.dto.MeetingRoomQueryDTO;
import org.flowengine.admin.application.meeting.vo.MeetingRoomVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingRoomEntity;

import java.util.List;
import java.util.Optional;

/**
 * 会议室仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义会议室的数据访问接口
 */
public interface OaMeetingRoomRepository {

    /**
     * 根据ID查询会议室
     * 
     * @param id 会议室ID
     * @return 会议室实体
     */
    Optional<OaMeetingRoomEntity> findById(String id);

    /**
     * 查询所有启用的会议室
     * 
     * @return 会议室列表
     */
    List<OaMeetingRoomEntity> findAllEnabled();

    /**
     * 保存会议室
     * 
     * @param entity 会议室实体
     * @return 保存后的ID
     */
    String save(OaMeetingRoomEntity entity);

    /**
     * 更新会议室
     * 
     * @param entity 会议室实体
     * @return 是否更新成功
     */
    boolean updateById(OaMeetingRoomEntity entity);

    /**
     * 根据ID删除会议室
     * 
     * @param id 会议室ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 分页查询会议室
     * 
     * @param page 分页对象
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<MeetingRoomVO> selectMeetingRoomPage(Page<MeetingRoomVO> page, MeetingRoomQueryDTO dto);
}
