package org.flowengine.community.domain.model.community.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 社区小组成员聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
public class CommunityGroupMember implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long groupId;
    private String userId;
    private String userName;
    private String userAvatar;
    private String identity;
    private Integer discussCount;
    private Integer replyCount;
    private String muteStatus;
    private LocalDateTime muteEndTime;
    private String joinType;
    private LocalDateTime joinTime;
    private String tenantCode;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}