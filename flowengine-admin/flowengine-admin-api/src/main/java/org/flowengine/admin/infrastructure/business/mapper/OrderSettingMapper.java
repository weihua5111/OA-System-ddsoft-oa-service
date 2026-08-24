package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.OrderSettingEntity;

/**
 * 订单设置 Mapper 接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface OrderSettingMapper extends BaseMapper<OrderSettingEntity> {

}
