package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户排名 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "用户排名VO")
public class UserRankingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "排名")
    private Integer rank;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户头像")
    private String avatar;

    @Schema(description = "得分")
    private Integer score;

    @Schema(description = "用时（分钟）")
    private Integer duration;

    @Schema(description = "提交时间")
    private Long submitTime;
}
