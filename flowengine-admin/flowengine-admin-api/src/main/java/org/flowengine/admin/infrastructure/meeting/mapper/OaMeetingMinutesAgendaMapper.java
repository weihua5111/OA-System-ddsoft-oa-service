package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingMinutesAgendaEntity;

/**
 * 会议纪要议程Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingMinutesAgendaMapper extends BaseMapper<OaMeetingMinutesAgendaEntity> {

    /**
     * 根据纪要ID删除所有议程
     */
    int deleteByMinutesId(@Param("minutesId") String minutesId);
}
