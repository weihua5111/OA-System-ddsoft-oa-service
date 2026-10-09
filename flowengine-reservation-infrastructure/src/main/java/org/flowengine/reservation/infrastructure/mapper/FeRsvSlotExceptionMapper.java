package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotExceptionPO;

/**
 * 时段例外 Mapper。
 * 20261007-chenweihua：本表无 jsonb 列，全部走 BaseMapper 自动方法。
 */
public interface FeRsvSlotExceptionMapper extends BaseMapper<FeRsvSlotExceptionPO> {
}
