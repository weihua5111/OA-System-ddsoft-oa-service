package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.meeting.vo.MeetingLogVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingLogEntity;

/**
 * 会议日志Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingLogMapper extends BaseMapper<OaMeetingLogEntity> {

    /**
     * 根据表ID删除所有日志
     */
    int deleteByTableId(@Param("tableId") String tableId);

    /**
     * 分页查询会议日志
     */
    IPage<MeetingLogVO> selectMeetingLogPage(Page<MeetingLogVO> page, @Param("tableId") String tableId);
}
