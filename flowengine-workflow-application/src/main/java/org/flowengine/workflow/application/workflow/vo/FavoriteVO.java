package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 收藏VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class FavoriteVO {

    private Long id;
    private String favoriteId;
    private String favoriteType;
    private String favoriteUserId;
    private String favoriteUserName;
    private String procKey;
    private String procName;
    private String instId;
    private String folderName;
    private Integer sortOrder;
    private String status;
    private LocalDateTime favoriteTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
