package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 书签VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class BookmarkVO {

    private Long id;
    private Long userId;
    private String userName;
    private String instId;
    private String procId;
    private String procName;
    private String bookmarkName;
    private String bookmarkUrl;
    private String bookmarkType;
    private String description;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
