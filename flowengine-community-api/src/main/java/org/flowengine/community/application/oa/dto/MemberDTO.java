package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目成员 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "项目成员DTO")
public class MemberDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "角色")
    private String role;

    @Schema(description = "是否已读")
    private Boolean isRead;
}