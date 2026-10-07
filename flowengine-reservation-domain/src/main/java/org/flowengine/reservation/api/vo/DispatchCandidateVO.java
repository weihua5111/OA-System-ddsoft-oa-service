package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 派单候选出参。
 * 20261007-chenweihua：字段与前端 {@code Api.Reservation.DispatchCandidate} 对应。
 * matchReason 由后端给出而不是前端拼：命中原因来自规则链的实际计算过程，
 * 前端只能猜「大概是因为技能匹配」，而后台要按这个原因做派单复盘。
 */
@Data
@Schema(description = "派单候选")
public class DispatchCandidateVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "受约人用户主键")
    private String userId;

    @Schema(description = "资源主键")
    private String resourceId;

    @Schema(description = "受约人姓名")
    private String userName;

    @Schema(description = "今日在途单量")
    private Integer loadToday;

    @Schema(description = "综合评分")
    private Double score;

    @Schema(description = "距离（公里），无地理信息时为 null")
    private Double distanceKm;

    @Schema(description = "命中原因")
    private String matchReason;

    @Schema(description = "资源标签")
    private List<String> tags;
}
