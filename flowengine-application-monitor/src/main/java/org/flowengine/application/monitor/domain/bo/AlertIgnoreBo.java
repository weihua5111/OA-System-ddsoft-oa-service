package org.flowengine.application.monitor.domain.bo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 告警忽略对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "告警忽略对象")
public class AlertIgnoreBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "告警历史ID")
    private Long alertHistoryId;

    @Schema(description = "忽略原因")
    private String reason;

    @Schema(description = "忽略截止时间")
    private Long expireTime;

    @Schema(description = "忽略类型（single/batch/permanent）")
    private String ignoreType;
}
