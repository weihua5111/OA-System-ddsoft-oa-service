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
 * 定时摘要订阅（im_ai_digest_sub），每用户一条。
 * 20261227-chenweihua：lastRunDate 作为跨实例幂等闸门，避免同一用户同一天重复生成摘要。
 */
@Data
@TableName("im_ai_digest_sub")
public class ImAiDigestSub implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;
    private String tenantId;
    /** 1 启用 / 0 停用 */
    private Integer enabled;
    /** 每天生成摘要的小时（0-23，默认 9 点） */
    private Integer runHour;
    private LocalDate lastRunDate;
    private LocalDateTime updatedAt;
}
