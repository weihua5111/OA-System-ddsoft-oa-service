package org.flowengine.crm.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmFollowupPO;

/**
 * 20261026-chenweihua
 * CRM 跟进记录 Mapper。
 * 纯 CRUD，无非平凡 SQL，故不写注解 SQL（规范 §1.1：零 XML、零裸 SQL）。
 */
@Mapper
public interface FeCrmFollowupMapper extends BaseMapper<FeCrmFollowupPO> {
}
