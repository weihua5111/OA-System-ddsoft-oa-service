package org.flowengine.community.domain.model.community.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 社区小组聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
public class CommunityGroup implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String groupName;
    private String groupIcon;
    private String groupType;
    private Long categoryId;
    private String announcement;
    private Integer memberCount;
    private Integer maxMemberCount;
    private Integer followCount;
    private Integer articleCount;
    private String groupLevel;
    private String createUserId;
    private String createUserName;
    private String status;
    private Integer topSort;
    private Integer heatValue;
    private String tenantCode;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}