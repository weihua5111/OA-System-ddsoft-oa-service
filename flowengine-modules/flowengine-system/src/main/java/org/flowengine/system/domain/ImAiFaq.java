package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM AI FAQ 知识条目（im_ai_faq）。
 * 20261227-chenweihua：用于推荐回复的确定性匹配；keywords 为逗号/空格分隔的检索词。
 */
@Data
@TableName("im_ai_faq")
public class ImAiFaq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String question;
    private String answer;
    private String keywords;
    private String category;
    /** 1 启用 / 0 停用 */
    private Integer enabled;
    private Integer hitCount;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
