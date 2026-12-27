package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 定时摘要产出（im_ai_digest）。
 * 20261227-chenweihua：按用户 + 日期保留摘要文本，供前端「定时摘要」历史查看。
 */
@Data
@TableName("im_ai_digest")
public class ImAiDigest implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long userId;
    private LocalDate digestDate;
    private String content;
    private LocalDateTime createdAt;
}
