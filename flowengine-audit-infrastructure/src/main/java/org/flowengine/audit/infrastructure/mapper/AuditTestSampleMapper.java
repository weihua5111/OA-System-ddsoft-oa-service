package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditTestSampleDO;

/** audit_test_sample 数据访问。 */
@Mapper
public interface AuditTestSampleMapper extends BaseMapper<AuditTestSampleDO> {
}
