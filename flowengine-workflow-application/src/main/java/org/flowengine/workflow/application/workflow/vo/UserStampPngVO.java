package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 用户印章PNG VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class UserStampPngVO {

    private Long id;
    private String stampId;
    private String userId;
    private String userName;
    private String stampPath;
    private String stampType;
    private Integer width;
    private Integer height;
    private Integer isDefault;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
