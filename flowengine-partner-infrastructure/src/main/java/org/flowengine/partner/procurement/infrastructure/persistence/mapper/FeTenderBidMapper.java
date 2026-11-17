package org.flowengine.partner.procurement.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderBidPO;

/**
 * 投标文件 Mapper（06 卷）。20261117-chenweihua：纯 CRUD，零 XML、零裸 SQL；@Version 乐观锁由 PO 承载。
 */
@Mapper
public interface FeTenderBidMapper extends BaseMapper<FeTenderBidPO> {
}