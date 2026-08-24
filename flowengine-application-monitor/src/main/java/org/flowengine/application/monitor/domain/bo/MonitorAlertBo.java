package org.flowengine.application.monitor.domain.bo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 监控告警查询对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "监控告警查询对象")
public class MonitorAlertBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "告警名称")
    private String name;

    @Schema(description = "告警类型")
    private String alertType;

    @Schema(description = "告警级别（info/warn/error/critical）")
    private String level;

    @Schema(description = "启用状态（0禁用 1启用）")
    private Integer status;

    @Schema(description = "应用名称")
    private String appName;
}
