package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditStdBizDomainDO;

/** audit_std_biz_domain 数据访问。 */
@Mapper
public interface AuditStdBizDomainMapper extends BaseMapper<AuditStdBizDomainDO> {
}
