package org.flowengine.app.web.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 书签视图对象
 * <p>时间以字符串返回，避免前端时区解析差异。</p>
 */
@Data
@Schema(description = "书签视图对象")
public class EcBookmarkVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "书签标题")
    private String title;

    @Schema(description = "书签地址")
    private String url;

    @Schema(description = "排序号")
    private Integer sortNo;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;
}
