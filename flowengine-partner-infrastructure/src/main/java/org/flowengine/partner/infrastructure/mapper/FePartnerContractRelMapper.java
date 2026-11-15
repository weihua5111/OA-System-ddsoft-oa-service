package org.flowengine.partner.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerContractRelPO;

/**
 * 20261115-chenweihua
 * 伙伴合同/客户关联 Mapper。纯 CRUD，无非平凡 SQL（契约 00 卷：零 XML、零裸 SQL）。
 */
@Mapper
public interface FePartnerContractRelMapper extends BaseMapper<FePartnerContractRelPO> {
}
