package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndSeriesValuePO;

/**
 * 20261115-chenweihua
 * 月度序列 Mapper。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndSeriesValueMapper extends BaseMapper<IndSeriesValuePO> {
}