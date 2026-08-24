package org.flowengine.domain.model.vote.aggregate;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 20260417-用户投票答案聚合根
 * 迁移自 jeespring-community/vote/VoteUserAnswer.java
 *
 * 记录用户投票的答案
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VoteUserAnswer {

    /** 主键ID */
    private Long id;

    /** 投票选项ID */
    private Long parentId;

    /** 用户ID */
    private Long userId;

    /** 用户选择的答案（逗号分隔的选项索引） */
    private String answer;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志 */
    private String delFlag;

    /** 租户编号 */
    private Long tenantId;
}
