package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndOpsTracePO;

/**
 * 20261115-chenweihua
 * 血缘溯源轨迹 Mapper（ind_ops_trace）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndOpsTraceMapper extends BaseMapper<IndOpsTracePO> {
}
