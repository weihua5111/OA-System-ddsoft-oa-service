package org.dromara.system.domain.bo;

import io.github.linpeilie.BaseMapper;
import org.dromara.system.domain.SysWebsocketConfig;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SysWebsocketConfigBoToSysWebsocketConfigMapper extends BaseMapper<SysWebsocketConfigBo, SysWebsocketConfig> {
}
