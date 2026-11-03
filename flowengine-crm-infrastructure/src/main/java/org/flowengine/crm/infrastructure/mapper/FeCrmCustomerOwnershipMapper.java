package org.flowengine.crm.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerOwnershipPO;

/**
 * 20261103-chenweihua（BP-10）
 * CRM 客户归属变更流水 Mapper。
 *
 * <p>零 XML、零裸 SQL：全部查询由 infrastructure 侧的仓储实现用条件构造器拼装，
 * 这里只声明继承 BaseMapper 的空接口，由 {@code @MapperScan("org.flowengine.**.mapper")} 自动注册。
 */
public interface FeCrmCustomerOwnershipMapper extends BaseMapper<FeCrmCustomerOwnershipPO> {
}
