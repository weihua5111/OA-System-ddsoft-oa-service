package org.flowengine.partner.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerPO;

/**
 * 20261115-chenweihua
 * 伙伴主档 Mapper。
 * 纯 CRUD，无非平凡 SQL，故不写注解 SQL（契约 00 卷：零 XML、零裸 SQL）。
 */
@Mapper
public interface FePartnerMapper extends BaseMapper<FePartnerPO> {
}