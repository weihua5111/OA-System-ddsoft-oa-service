package org.flowengine.meeting.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.meeting.infrastructure.persistence.MeetingMaterialPO;

/**
 * 会议材料 Mapper。动态查询由 RepositoryImpl 用 LambdaQueryWrapper 组装，零裸 SQL。
 */
@Mapper
public interface MeetingMaterialMapper extends BaseMapper<MeetingMaterialPO> {
}
