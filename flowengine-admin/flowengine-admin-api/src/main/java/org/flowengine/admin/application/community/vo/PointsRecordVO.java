package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 积分流水 VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "积分流水VO")
public class PointsRecordVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "流水ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "业务类型")
    private String bizType;

    @Schema(description = "业务类型描述")
    private String bizTypeName;

    @Schema(description = "关联ID（问题/回答）")
    private Long refId;

    @Schema(description = "积分变动，正加负减")
    private Integer delta;

    @Schema(description = "变动前可用积分")
    private Integer beforePoints;

    @Schema(description = "变动后可用积分")
    private Integer afterPoints;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}