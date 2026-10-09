package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvNotifyTplPO;

/**
 * 通知模板 Mapper。
 * 20261007-chenweihua：本表无 jsonb 列，全部走 BaseMapper 自动方法。
 */
public interface FeRsvNotifyTplMapper extends BaseMapper<FeRsvNotifyTplPO> {
}
