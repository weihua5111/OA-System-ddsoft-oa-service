package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 通知公告持久化对象（ind_notice）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_notice")
public class IndNoticePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String type;

    private String text;

    private String noticeDate;

    private Integer sortNo;

    private String tenantId;
}
