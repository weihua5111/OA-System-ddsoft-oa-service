package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImSysMsgContentPO;

import java.util.List;

/**
 * IM系统消息内容Mapper
 */
@Mapper
public interface ImSysMsgContentMapper extends BaseMapper<ImSysMsgContentPO> {

    List<ImSysMsgContentPO> selectByToUserId(@Param("toUserId") String toUserId);

    long countUnreadByToUserId(@Param("toUserId") String toUserId);

    int markAsRead(@Param("msgId") String msgId);

    int markAllAsRead(@Param("toUserId") String toUserId);
}
