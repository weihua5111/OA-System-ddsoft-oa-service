package org.flowengine.crm.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCampaignLogPO;

/**
 * 20261030-chenweihua
 * CRM 营销活动日志 Mapper。
 *
 * <p>零 XML、零裸 SQL：条件由仓储实现用条件构造器拼装，
 * 这里只声明继承 BaseMapper 的空接口，由 {@code @MapperScan("org.flowengine.**.mapper")} 自动注册。
 */
public interface FeCrmCampaignLogMapper extends BaseMapper<FeCrmCampaignLogPO> {
}
