package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditSodScanLogDO;

/** audit_sod_scan_log 数据访问。 */
@Mapper
public interface AuditSodScanLogMapper extends BaseMapper<AuditSodScanLogDO> {
}
