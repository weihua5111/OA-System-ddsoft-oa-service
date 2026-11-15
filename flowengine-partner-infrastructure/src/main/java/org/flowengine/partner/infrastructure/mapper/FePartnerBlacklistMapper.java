package org.flowengine.partner.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerBlacklistPO;

/**
 * 20261115-chenweihua
 * 伙伴黑名单/灰名单 Mapper。纯 CRUD，无非平凡 SQL（契约 00 卷：零 XML、零裸 SQL）。
 */
@Mapper
public interface FePartnerBlacklistMapper extends BaseMapper<FePartnerBlacklistPO> {
}