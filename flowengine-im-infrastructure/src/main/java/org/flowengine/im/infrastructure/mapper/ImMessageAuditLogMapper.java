package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.im.domain.model.entity.ImMessageAuditLog;

/**
 * IM消息审计日志Mapper
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Mapper
public interface ImMessageAuditLogMapper extends BaseMapper<ImMessageAuditLog> {
}
