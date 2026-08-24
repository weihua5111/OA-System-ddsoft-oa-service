package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 成员申请 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "成员申请DTO")
public class MemberApplyDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "申请类型: join-加入, leave-离开")
    private String applyType;

    @Schema(description = "申请ID")
    private Long id;

    @Schema(description = "小组ID")
    private Long groupId;

    @Schema(description = "申请用户ID")
    private String userId;

    @Schema(description = "被邀请用户ID")
    private String invitedUserId;

    @Schema(description = "申请状态: 0-待审核, 1-通过, 2-拒绝")
    private Integer status;

    @Schema(description = "申请理由")
    private String reason;
}
