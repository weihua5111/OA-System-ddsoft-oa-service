package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 系统健康状态视图对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "系统健康状态视图对象")
public class SystemHealthVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "健康状态（UP/DOWN/UNKNOWN）")
    private String status;

    @Schema(description = "数据库健康")
    private boolean databaseUp;

    @Schema(description = "Redis健康")
    private boolean redisUp;

    @Schema(description = "磁盘健康")
    private boolean diskUp;

    @Schema(description = "应用启动时间")
    private long uptime;

    @Schema(description = "各组件健康详情")
    private Map<String, Object> components;
}
