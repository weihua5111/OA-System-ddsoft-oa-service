package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** ArticleReplyInfo（domain 模型，字段严格对齐 ArticleReplyInfoPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleReplyInfo {

    private Long id;
    private String articleId;
    private String replyId;
    private String userId;
    private String userName;
    private String userPhoto;
    private String topFlag;
    private LocalDateTime topDate;
    private String eliteFlag;
    private LocalDateTime eliteDate;
    private String auditStatus;
    private LocalDateTime auditDate;
    private String auditUserId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
