package org.flowengine.infrastructure.im.po;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ImReplyContentPO {
    private Long id;
    private Long userId;
    private String assistantId;
    private String keyword;
    private String replyContent;
    private Integer matchMode;
    private Boolean isEnabled;
    private Boolean isHotspot;
    private Integer likeCount;
    private Integer dislikeCount;
    private BigDecimal totalScore;
    private BigDecimal avgScore;
    private Integer ratingCount;
    private Integer useCount;
    private Integer delFlag;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
