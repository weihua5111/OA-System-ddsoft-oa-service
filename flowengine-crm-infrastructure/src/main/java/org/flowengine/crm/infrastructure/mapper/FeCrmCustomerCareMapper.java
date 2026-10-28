package org.flowengine.crm.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerCarePO;

/**
 * 20261026-chenweihua
 * CRM 客户关怀 Mapper。
 *
 * <p>零 XML、零裸 SQL：全部查询由基础设施侧的仓储实现用条件构造器拼装，
 * 这里只声明继承 BaseMapper 的空接口，由 {@code @MapperScan("org.flowengine.**.mapper")} 自动注册。
 */
public interface FeCrmCustomerCareMapper extends BaseMapper<FeCrmCustomerCarePO> {
}
