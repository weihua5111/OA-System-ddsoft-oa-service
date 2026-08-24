package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.meeting.dto.MeetingQueryDTO;
import org.flowengine.admin.application.meeting.vo.MeetingStatisticsVO;
import org.flowengine.admin.application.meeting.vo.MeetingVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingEntity;

import java.util.List;

/**
 * 会议Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingMapper extends BaseMapper<OaMeetingEntity> {

    /**
     * 分页查询会议列表
     */
    IPage<MeetingVO> selectMeetingPage(Page<MeetingVO> page, @Param("dto") MeetingQueryDTO dto);

    /**
     * 查询会议统计数据
     */
    List<MeetingStatisticsVO.StatusCount> selectMeetingStatistics();
}
