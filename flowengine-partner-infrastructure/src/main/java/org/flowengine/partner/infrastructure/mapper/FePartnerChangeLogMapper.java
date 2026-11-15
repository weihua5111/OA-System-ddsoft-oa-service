package org.flowengine.partner.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerChangeLogPO;

/**
 * 20261115-chenweihua
 * 伙伴变更流水 Mapper。纯 CRUD，无非平凡 SQL（契约 00 卷：零 XML、零裸 SQL）。
 * 只写不改的纪律在仓储端口层落实（不提供 update/delete 方法）。
 */
@Mapper
public interface FePartnerChangeLogMapper extends BaseMapper<FePartnerChangeLogPO> {
}