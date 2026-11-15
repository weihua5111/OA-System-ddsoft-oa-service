package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 口径版本历史持久化对象（ind_caliber_version）。内部行 bigint 雪花主键。
 */
@Data
@Accessors(chain = true)
@TableName("ind_caliber_version")
public class IndCaliberVersionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String indicatorId;

    private String caliberName;

    private String version;

    private String effectiveFrom;

    private String effectiveTo;

    private String note;

    private String operator;

    private LocalDateTime changedAt;

    private String tenantId;
}