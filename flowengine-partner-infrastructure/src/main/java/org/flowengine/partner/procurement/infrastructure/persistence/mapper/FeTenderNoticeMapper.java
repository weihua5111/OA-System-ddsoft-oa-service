package org.flowengine.partner.procurement.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderNoticePO;

/**
 * 招标公告 Mapper（06 卷）。20261117-chenweihua：纯 CRUD，零 XML、零裸 SQL。
 */
@Mapper
public interface FeTenderNoticeMapper extends BaseMapper<FeTenderNoticePO> {
}