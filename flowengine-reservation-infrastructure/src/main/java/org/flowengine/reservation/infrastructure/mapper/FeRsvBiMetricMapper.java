package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.domain.entity.FeRsvBiMetric;

/**
 * BI 指标配置 Mapper。params jsonb 手写 SQL。
 */
@Mapper
public interface FeRsvBiMetricMapper extends BaseMapper<FeRsvBiMetric> {

    int insertWithJsonb(@Param("m") FeRsvBiMetric metric);

    int updateWithJsonb(@Param("m") FeRsvBiMetric metric);
}
