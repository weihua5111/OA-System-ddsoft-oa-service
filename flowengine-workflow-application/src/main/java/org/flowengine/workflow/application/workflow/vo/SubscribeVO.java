package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 订阅VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class SubscribeVO {

    private Long id;
    private String subscribeId;
    private String subscribeType;
    private String subscribeUserId;
    private String subscribeUserName;
    private String procKey;
    private String procName;
    private String instId;
    private String status;
    private LocalDateTime subscribeTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
