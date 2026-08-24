package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 投票状态更新DTO
 */
@Schema(description = "投票状态更新")
public class VoteUpdateStateDTO {

    /** 投票ID */
    @NotNull(message = "投票ID不能为空")
    @Schema(description = "投票ID")
    private Long id;

    /** 状态：1未发布 2已发布 3已开始 4已结束 */
    @NotNull(message = "状态不能为空")
    @Schema(description = "状态：1未发布 2已发布 3已开始 4已结束")
    private Integer state;

    public VoteUpdateStateDTO() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getState() {
        return state;
    }

    public void setState(Integer state) {
        this.state = state;
    }
}
