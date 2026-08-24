package org.dromara.system.domain.vo;

import io.github.linpeilie.BaseMapper;
import org.dromara.system.domain.SysWebsocketConfig;
import org.dromara.system.domain.SysWebsocketConfigToSysWebsocketConfigVoMapper;
import org.mapstruct.Mapper;

/**
 * SysWebsocketConfig VO 到 PO 的转换器
 *
 * @author 陈伟华
 */
@Mapper(componentModel = "spring",
    uses = {SysWebsocketConfigToSysWebsocketConfigVoMapper.class}
)
public interface SysWebsocketConfigVoToSysWebsocketConfigMapper extends BaseMapper<SysWebsocketConfigVo, SysWebsocketConfig> {

}
