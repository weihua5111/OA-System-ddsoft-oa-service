package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * InfoNotice（domain 模型）。
 *
 * <p>字段与 infrastructure 的 InfoNoticePO 一一对应，
 * 使 application 层的 BeanUtil.copyProperties / VO 转换行为保持原样。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoNotice {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private String type;
    private String title;
    private String content;
    private String sourceType;
    private String sourceId;
    private String sourceUserId;
    private String sourceUserName;
    private String targetUserId;
    private String url;
    private String isRead;
    private LocalDateTime readTime;
}
