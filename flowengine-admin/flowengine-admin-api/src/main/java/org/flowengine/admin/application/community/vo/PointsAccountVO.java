package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 积分账户 VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "积分账户VO")
public class PointsAccountVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "账户ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "总积分")
    private Integer totalPoints;

    @Schema(description = "冻结积分")
    private Integer frozenPoints;

    @Schema(description = "可用积分")
    private Integer availablePoints;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}