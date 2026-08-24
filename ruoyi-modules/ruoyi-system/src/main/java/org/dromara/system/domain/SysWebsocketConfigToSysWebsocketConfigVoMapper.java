package org.dromara.system.domain;

import io.github.linpeilie.BaseMapper;
import org.dromara.system.domain.bo.SysWebsocketConfigBoToSysWebsocketConfigMapper;
import org.dromara.system.domain.vo.SysWebsocketConfigVo;
import org.dromara.system.domain.vo.SysWebsocketConfigVoToSysWebsocketConfigMapper;
import org.mapstruct.Mapper;

/**
 * SysWebsocketConfig PO 到 VO 的转换器
 *
 * @author 陈伟华
 */
@Mapper(componentModel = "spring",
    uses = {SysWebsocketConfigBoToSysWebsocketConfigMapper.class, SysWebsocketConfigVoToSysWebsocketConfigMapper.class}
)
public interface SysWebsocketConfigToSysWebsocketConfigVoMapper extends BaseMapper<SysWebsocketConfig, SysWebsocketConfigVo> {

}
