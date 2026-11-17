package org.flowengine.partner.procurement.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderContactPO;

/**
 * 门户联系信息 Mapper（06 卷）。20261117-chenweihua：纯 CRUD，零 XML、零裸 SQL。
 */
@Mapper
public interface FeTenderContactMapper extends BaseMapper<FeTenderContactPO> {
}