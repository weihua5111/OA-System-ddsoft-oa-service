package org.flowengine.market.application.common.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 书籍排行榜VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "书籍排行榜VO")
public class BookRankingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "排名")
    private Integer rank;

    @Schema(description = "书籍ID")
    private String bookId;

    @Schema(description = "书籍名称")
    private String bookName;

    @Schema(description = "作者")
    private String author;

    @Schema(description = "阅读量")
    private Long readCount;

    @Schema(description = "评分")
    private Double rating;

    @Schema(description = "封面图")
    private String coverUrl;
}
