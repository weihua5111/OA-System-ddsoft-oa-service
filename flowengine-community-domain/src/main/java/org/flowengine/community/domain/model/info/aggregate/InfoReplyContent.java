package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 信息回复正文（domain 模型）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoReplyContent {

    private Long id;
    private String handlerReplyContent;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
