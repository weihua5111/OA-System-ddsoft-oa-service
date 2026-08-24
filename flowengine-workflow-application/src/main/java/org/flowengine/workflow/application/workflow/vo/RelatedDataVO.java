package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 关联数据VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class RelatedDataVO {

    private Long id;
    private String dataId;
    private String instId;
    private String stepId;
    private String dataType;
    private String dataKey;
    private String dataValue;
    private Long createUser;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
