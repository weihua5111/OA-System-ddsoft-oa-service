package org.flowengine.application.topology.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260417-分享信息VO
 */
@Data
public class ShareInfoVO {

    /** 主键ID */
    private Long id;

    /** 拓扑图ID */
    private Long topologyId;

    /** 拓扑图名称 */
    private String topologyName;

    /** 分享类型 */
    private String shareType;

    /** 分享类型名称 */
    private String shareTypeName;

    /** 分享人ID */
    private Long shareUserId;

    /** 分享人名称 */
    private String shareUserName;

    /** 分享状态 */
    private String status;

    /** 分享状态名称 */
    private String statusName;

    /** 分享链接 */
    private String shareUrl;

    /** 分享码 */
    private String shareCode;

    /** 分享有效期开始时间 */
    private LocalDateTime validStartTime;

    /** 分享有效期结束时间 */
    private LocalDateTime validEndTime;

    /** 是否需要密码 */
    private String needPassword;

    /** 创建时间 */
    private LocalDateTime createTime;
}
