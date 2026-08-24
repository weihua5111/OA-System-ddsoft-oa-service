package org.flowengine.market.application.common.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 贡献者排行榜VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "贡献者排行榜VO")
public class ContributorVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "排名")
    private Integer rank;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "头像")
    private String avatar;

    @Schema(description = "贡献值")
    private Long contributionValue;

    @Schema(description = "作品数")
    private Integer workCount;
}