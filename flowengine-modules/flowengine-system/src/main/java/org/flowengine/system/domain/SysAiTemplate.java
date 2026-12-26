package org.flowengine.system.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/** 团队模板：智能体/工作流/提示词/UI Schema 等可复用资产。 */
@Data
@TableName("sys_ai_template")
public class SysAiTemplate implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "template_id", type = IdType.AUTO) private Long templateId;
    private String tenantId;
    private Long spaceId;
    private String code;
    private String name;
    private String category;
    private String description;
    private String contentJson;
    private String tags;
    private Integer version;
    private String status;
    private String shareToken;
    private Boolean shareEnabled;
    private String shareAclJson;
    private LocalDateTime shareExpiresAt;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
