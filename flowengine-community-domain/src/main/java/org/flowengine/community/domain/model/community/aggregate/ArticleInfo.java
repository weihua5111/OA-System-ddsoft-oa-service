package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** ArticleInfo（domain 模型，字段严格对齐 ArticleInfoPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleInfo {

    private Long id;
    private String articleTitle;
    private String articleContent;
    private String moduleId;
    private String columnId;
    private String classId;
    private String userId;
    private String userName;
    private String userPhoto;
    private Integer readCount;
    private Integer likeCount;
    private Integer commentCount;
    private Integer shareCount;
    private String topFlag;
    private LocalDateTime topDate;
    private String eliteFlag;
    private LocalDateTime eliteDate;
    private String auditStatus;
    private LocalDateTime auditDate;
    private String auditUserId;
    /** 状态（article_info.status char(1)，能力创建口径 '1'） */
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
