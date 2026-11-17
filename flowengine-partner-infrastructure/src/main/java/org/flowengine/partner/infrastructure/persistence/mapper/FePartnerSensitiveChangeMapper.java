package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerSensitiveChangePO;

/**
 * 20261116-chenweihua
 * 伙伴敏感变更 Mapper。纯 CRUD，无非平凡 SQL（契约 00 卷：零 XML、零裸 SQL）。
 */
@Mapper
public interface FePartnerSensitiveChangeMapper extends BaseMapper<FePartnerSensitiveChangePO> {
}
