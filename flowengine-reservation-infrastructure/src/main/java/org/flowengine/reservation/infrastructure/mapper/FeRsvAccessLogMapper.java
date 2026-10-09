package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvAccessLogPO;

/**
 * 门禁核验记录 Mapper。纯插入 + 统计，BaseMapper 足够，记录不可变无需更新方法。
 */
@Mapper
public interface FeRsvAccessLogMapper extends BaseMapper<FeRsvAccessLogPO> {
}
