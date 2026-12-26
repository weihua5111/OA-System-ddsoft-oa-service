package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditSodDemoGrantDO;

/** audit_sod_demo_grant 数据访问（演示授权名册）。 */
@Mapper
public interface AuditSodDemoGrantMapper extends BaseMapper<AuditSodDemoGrantDO> {
}
