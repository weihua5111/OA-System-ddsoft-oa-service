package org.flowengine.market.application.common.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ????VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ForumPostVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String title;
    private String content;
    private String category;
    private String userId;
    private String userName;
    private Integer replyCount;
    private Integer viewCount;
    private Integer likeCount;
    private String isEssence;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
