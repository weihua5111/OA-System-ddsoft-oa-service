package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 投票状态更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "投票状态更新DTO")
public class VoteUpdateStateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "投票ID")
    private Long id;

    @Schema(description = "状态: 0-禁用, 1-启用")
    private Integer status;

    @Schema(description = "状态")
    private Integer state;

    @Schema(description = "是否结束")
    private Integer isFinished;
}
