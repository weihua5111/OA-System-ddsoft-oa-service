package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditStdHandbookItemRelDO;

/** audit_std_handbook_item_rel 数据访问。 */
@Mapper
public interface AuditStdHandbookItemRelMapper extends BaseMapper<AuditStdHandbookItemRelDO> {
}
