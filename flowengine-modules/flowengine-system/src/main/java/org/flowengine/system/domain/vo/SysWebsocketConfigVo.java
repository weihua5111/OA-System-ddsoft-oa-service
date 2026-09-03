package org.flowengine.system.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysWebsocketConfig;

/**
 * WebSocket限流配置视图对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SysWebsocketConfigVo extends SysWebsocketConfig {

}
