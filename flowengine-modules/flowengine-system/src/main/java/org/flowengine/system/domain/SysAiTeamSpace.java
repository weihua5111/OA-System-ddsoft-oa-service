package org.flowengine.system.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/** 团队空间：模板与协作成员的租户级容器。 */
@Data
@TableName("sys_ai_team_space")
public class SysAiTeamSpace implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "space_id", type = IdType.AUTO) private Long spaceId;
    private String tenantId;
    private String code;
    private String name;
    private String description;
    private Long owner;
    private String visibility;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
