package org.flowengine.meeting.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.meeting.infrastructure.persistence.MeetingRoomPO;

/**
 * 会议室 Mapper。动态筛选由 RepositoryImpl 用 LambdaQueryWrapper 组装，零裸 SQL。
 */
@Mapper
public interface MeetingRoomMapper extends BaseMapper<MeetingRoomPO> {

    /** 行锁：事务内串行化同一会议室的占用写入，FOR UPDATE 必须落在事务里才有意义。 */
    @Select("SELECT id FROM mt_room WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    Long lockById(@Param("id") Long id);
}
