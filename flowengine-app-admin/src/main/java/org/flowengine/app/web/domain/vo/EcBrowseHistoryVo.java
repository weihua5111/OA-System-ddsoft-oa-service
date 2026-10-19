package org.flowengine.app.web.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 浏览历史视图对象
 * <p>时间以字符串返回，避免前端时区解析差异。</p>
 */
@Data
@Schema(description = "浏览历史视图对象")
public class EcBrowseHistoryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "页面标题")
    private String title;

    @Schema(description = "页面地址")
    private String url;

    @Schema(description = "最近访问时间")
    private String visitTime;

    @Schema(description = "创建时间")
    private String createTime;
}
