package org.flowengine.community.domain.model.community.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 社区小组文章聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
public class CommunityGroupArticle implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long groupId;
    private Long articleId;
    private String userId;
    private String userName;
    private String auditStatus;
    private String auditorId;
    private String auditorName;
    private LocalDateTime auditTime;
    private String auditRemark;
    private String topFlag;
    private Integer topSort;
    private String recommendFlag;
    private String tenantCode;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}