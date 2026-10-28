package org.flowengine.crm.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPO;

/**
 * 20261026-chenweihua
 * CRM 回款单 Mapper。
 * 纯 CRUD，无非平凡 SQL，故不写注解 SQL（零 XML、零裸 SQL）。
 */
@Mapper
public interface FeCrmPaymentMapper extends BaseMapper<FeCrmPaymentPO> {
}
