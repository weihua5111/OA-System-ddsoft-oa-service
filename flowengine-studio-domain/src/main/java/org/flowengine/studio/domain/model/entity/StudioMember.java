package org.flowengine.studio.domain.model.entity;

import lombok.Data;

/**
 * 项目成员。权限以这里为准。
 */
@Data
public class StudioMember {

    private Long id;

    private String projectId;
    private String userId;
    private String userName;
    private String role;
    private Integer delFlag;
}
