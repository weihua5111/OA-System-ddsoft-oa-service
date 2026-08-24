package org.flowengine.community.domain.model.community.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 社区小组申请聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
public class CommunityGroupApply implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long groupId;
    private String userId;
    private String userName;
    private String invitedUserId;
    private String invitedUserName;
    private String applyType;
    private String applyStatus;
    private String applyReason;
    private String handlerId;
    private String handlerName;
    private LocalDateTime handleTime;
    private String handleRemark;
    private String tenantCode;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}