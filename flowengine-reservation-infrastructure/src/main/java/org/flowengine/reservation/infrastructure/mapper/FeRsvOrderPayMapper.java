package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderPayPO;

/**
 * 支付/退费流水 Mapper。
 * 20261009-chenweihua：状态推进（带期望状态谓词，防并发回退/重复回调）原先在 XML，
 * 现改由仓储用 {@code LambdaUpdateWrapper} 表达，语义等价且不需要手写 SQL，
 * 本接口因此不再声明任何手写方法（规范 §5.7）。
 */
@Mapper
public interface FeRsvOrderPayMapper extends BaseMapper<FeRsvOrderPayPO> {
}
