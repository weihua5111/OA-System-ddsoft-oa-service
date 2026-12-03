package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * InfoArticleLog（domain 模型）。
 *
 * <p>字段与 infrastructure 的 InfoArticleLogPO 一一对应，
 * 使 application 层的 BeanUtil.copyProperties / VO 转换行为保持原样。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoArticleLog {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private Long articleId;
    private String articleTitle;
    private String operation;
    private String operatorId;
    private String operatorName;
    private LocalDateTime operateTime;
    private String auditStatus;
    private String auditRemark;
    private String detail;
}
