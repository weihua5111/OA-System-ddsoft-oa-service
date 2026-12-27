package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 托管关键词规则（im_ai_takeover_rule）。
 * 20261227-chenweihua：命中关键词时在未读聚合/摘要中提示跟进，只做提醒，不自动对外发送消息。
 */
@Data
@TableName("im_ai_takeover_rule")
public class ImAiTakeoverRule implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long userId;
    private String keyword;
    /** 当前仅支持 REMIND（生成提醒），保留扩展位 */
    private String action;
    /** 1 启用 / 0 停用 */
    private Integer enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
