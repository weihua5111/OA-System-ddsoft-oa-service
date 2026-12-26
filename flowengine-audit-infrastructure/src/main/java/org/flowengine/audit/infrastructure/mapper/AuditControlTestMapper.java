package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditControlTestDO;

/** audit_control_test 数据访问。 */
@Mapper
public interface AuditControlTestMapper extends BaseMapper<AuditControlTestDO> {
}
