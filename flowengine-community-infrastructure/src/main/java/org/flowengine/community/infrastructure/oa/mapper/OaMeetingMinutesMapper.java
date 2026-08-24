package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingMinutesPO;

/**
 * OA会议纪要Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaMeetingMinutesMapper extends BaseMapper<OaMeetingMinutesPO> {
}
