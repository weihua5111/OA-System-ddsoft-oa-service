package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.im.domain.model.entity.ImCalendar;
import java.util.List;

@Mapper
public interface ImCalendarMapper extends BaseMapper<ImCalendar> {
    List<ImCalendar> selectByUserId(@Param("userId") Long userId);
    List<ImCalendar> selectAll();
}
