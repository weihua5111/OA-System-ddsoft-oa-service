package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 台账列配置VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class FlowLedgerColumnVO {

    private Long id;
    private String columnId;
    private String columnName;
    private String columnTitle;
    private String columnType;
    private Integer columnWidth;
    private Integer sortable;
    private Integer searchable;
    private Integer visible;
    private Integer sortOrder;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
