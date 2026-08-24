package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImMsgReadRecordPO;

import java.util.List;

/**
 * message浼呭鑼额嚢鐠佹澘缍峂apper
 */
public interface ImMsgReadRecordMapper extends BaseMapper<ImMsgReadRecordPO> {

    List<ImMsgReadRecordPO> selectByMsgId(@Param("msgId") String msgId);

    long countByMsgIdAndUserId(@Param("msgId") String msgId, @Param("userId") String userId);

    int deleteByMsgId(@Param("msgId") String msgId);
}
