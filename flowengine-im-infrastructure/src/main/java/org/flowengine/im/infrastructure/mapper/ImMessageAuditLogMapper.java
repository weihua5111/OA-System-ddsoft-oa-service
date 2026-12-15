package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.im.domain.model.entity.ImMessageAuditLog;
import org.flowengine.im.infrastructure.persistence.po.ImMessageAuditLogPO;

/**
 * IM消息审计日志Mapper
 *
 */
@Mapper
public interface ImMessageAuditLogMapper extends BaseMapper<ImMessageAuditLogPO> {
}
