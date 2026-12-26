package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditAuthorityItemDO;

/** audit_authority_item 数据访问。 */
@Mapper
public interface AuditAuthorityItemMapper extends BaseMapper<AuditAuthorityItemDO> {
}
