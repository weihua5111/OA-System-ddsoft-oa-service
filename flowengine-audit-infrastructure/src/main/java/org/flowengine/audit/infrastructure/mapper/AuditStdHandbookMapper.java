package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditStdHandbookDO;

/** audit_std_handbook 数据访问。 */
@Mapper
public interface AuditStdHandbookMapper extends BaseMapper<AuditStdHandbookDO> {
}
