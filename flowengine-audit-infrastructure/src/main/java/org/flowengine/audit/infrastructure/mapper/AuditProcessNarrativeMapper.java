package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditProcessNarrativeDO;

/** audit_process_narrative 数据访问。 */
@Mapper
public interface AuditProcessNarrativeMapper extends BaseMapper<AuditProcessNarrativeDO> {
}
