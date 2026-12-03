package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
/** CollectedWork（domain 模型，字段严格对齐 CollectedWorkPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CollectedWork {

    private Long id;
    private String userId;
    private String userName;
    private String userPhoto;
    private String title;
    private String coverImage;
    private String description;
    private String category;
    private String tags;
    private Integer chapterCount;
    private Integer viewCount;
    private Integer collectCount;
    private BigDecimal scoreAvg;
    private Integer scoreCount;
    private Integer wordCount;
    private String status;
    private String isPublic;
    private String isRecommend;
    private String topFlag;
    private String auditStatus;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
