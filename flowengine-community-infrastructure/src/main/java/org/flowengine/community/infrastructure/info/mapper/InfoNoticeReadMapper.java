package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.info.persistence.InfoNoticeReadPO;

/**
 * 全员公告已读明细 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoNoticeReadMapper extends BaseMapper<InfoNoticeReadPO> {
}
