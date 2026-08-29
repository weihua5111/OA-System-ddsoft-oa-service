package org.flowengine.system.domain.bo;

import io.github.linpeilie.BaseMapper;
import org.flowengine.system.domain.SysWebsocketConfig;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SysWebsocketConfigBoToSysWebsocketConfigMapper extends BaseMapper<SysWebsocketConfigBo, SysWebsocketConfig> {
}
