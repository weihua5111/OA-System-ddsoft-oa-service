package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.PaymentConfigEntity;

/**
 * 支付配置Mapper
 */
@Mapper
public interface PaymentConfigMapper extends BaseMapper<PaymentConfigEntity> {
}
