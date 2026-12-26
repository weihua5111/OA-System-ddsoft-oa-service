package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditTestStepDO;

/** audit_test_step 数据访问。 */
@Mapper
public interface AuditTestStepMapper extends BaseMapper<AuditTestStepDO> {
}
