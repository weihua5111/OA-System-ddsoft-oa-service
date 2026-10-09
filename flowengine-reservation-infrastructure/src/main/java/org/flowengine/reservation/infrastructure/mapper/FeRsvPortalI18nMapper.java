package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPortalI18nPO;

/**
 * 门户文案多语言 Mapper。
 * 20261007-chenweihua：本表全是标量列，无 jsonb，BaseMapper 单表能力已足够，无需手写 SQL。
 */
@Mapper
public interface FeRsvPortalI18nMapper extends BaseMapper<FeRsvPortalI18nPO> {
}
