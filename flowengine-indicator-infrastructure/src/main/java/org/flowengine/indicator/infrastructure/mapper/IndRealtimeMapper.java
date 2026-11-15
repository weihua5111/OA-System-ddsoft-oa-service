package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndRealtimePO;

/**
 * 20261115-chenweihua
 * 实时值 Mapper（ind_realtime）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndRealtimeMapper extends BaseMapper<IndRealtimePO> {
}
