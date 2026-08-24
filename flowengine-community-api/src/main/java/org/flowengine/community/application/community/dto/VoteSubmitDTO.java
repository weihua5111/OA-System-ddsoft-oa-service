package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 投票提交 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "投票提交DTO")
public class VoteSubmitDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "投票ID")
    private Long voteId;

    @Schema(description = "选择的选项ID列表")
    private String selectedOptions;
}
