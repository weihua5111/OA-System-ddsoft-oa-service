package org.flowengine.application.topology.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 20260417-拓扑图成员DTO
 */
@Data
public class MemberDTO {

    /** 主键ID */
    private Long id;

    /** 拓扑图ID */
    private Long topologyId;

    /** 用户ID */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userImage;

    /** 成员类型：0-可编辑 1-只读 */
    private String memberType;

    /** 删除标志 */
    private String delFlag;
}
