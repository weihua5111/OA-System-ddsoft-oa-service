package org.flowengine.system.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/** 团队空间成员及角色（OWNER / ADMIN / EDITOR / VIEWER）。 */
@Data
@TableName("sys_ai_team_member")
public class SysAiTeamMember implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "member_id", type = IdType.AUTO) private Long memberId;
    private String tenantId;
    private Long spaceId;
    private Long userId;
    private String role;
    private LocalDateTime createdAt;
}
