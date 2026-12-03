package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 信息回复（domain 模型）。
 *
 * <p>字段与 infrastructure 的 {@code InfoArticleReplyPO} 一一对应，便于原样迁出
 * PO 访问逻辑而不改变任何业务语义。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoReply {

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
    private String isAcception;
    private Integer sort;
    private String fileUrls;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
