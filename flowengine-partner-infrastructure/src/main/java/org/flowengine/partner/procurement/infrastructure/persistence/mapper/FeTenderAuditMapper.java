package org.flowengine.partner.procurement.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderAuditPO;

/**
 * 采购流程审计 Mapper（06 卷）。20261117-chenweihua：纯 CRUD，零 XML、零裸 SQL；append-only 由服务层约束。
 */
@Mapper
public interface FeTenderAuditMapper extends BaseMapper<FeTenderAuditPO> {
}