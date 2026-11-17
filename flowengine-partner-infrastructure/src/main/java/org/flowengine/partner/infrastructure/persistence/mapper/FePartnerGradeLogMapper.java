package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerGradeLogPO;

/**
 * 20261116-chenweihua
 * 伙伴等级调整流水 Mapper。纯 CRUD，无非平凡 SQL（契约 00 卷：零 XML、零裸 SQL）。
 * 只写不改：仓储实现只调用 insert / selectList（契约 01 卷 §1.6）。
 */
@Mapper
public interface FePartnerGradeLogMapper extends BaseMapper<FePartnerGradeLogPO> {
}
