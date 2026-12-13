package org.flowengine.studio.domain.model.entity;

import lombok.Data;

/**
 * 项目分享令牌。明文便于再次出示链接，校验走哈希。
 */
@Data
public class StudioShare {

    private Long id;

    private String projectId;
    private String token;
    private String tokenHash;
    private String permission;
    private Integer delFlag;
}
