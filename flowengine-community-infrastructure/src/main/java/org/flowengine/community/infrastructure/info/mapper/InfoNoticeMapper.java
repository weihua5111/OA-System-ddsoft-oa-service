package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.info.persistence.InfoNoticePO;

/**
 * 信息通知公告 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoNoticeMapper extends BaseMapper<InfoNoticePO> {
}