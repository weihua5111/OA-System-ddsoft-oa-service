package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditRcmItemDO;

/** audit_rcm_item 数据访问。 */
@Mapper
public interface AuditRcmItemMapper extends BaseMapper<AuditRcmItemDO> {
}