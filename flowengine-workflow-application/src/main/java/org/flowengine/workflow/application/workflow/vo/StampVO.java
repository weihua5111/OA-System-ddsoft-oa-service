package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 印章VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class StampVO {

    private Long id;
    private Long userId;
    private String userName;
    private String stampName;
    private String stampPath;
    private String stampType;
    private Integer isDefault;
    private Integer width;
    private Integer height;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
