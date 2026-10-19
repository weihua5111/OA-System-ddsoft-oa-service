package org.flowengine.app.web.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 访问监控日志视图对象
 * <p>keywords 以字符串数组返回（库内为 JSON 数组字符串，读取时反序列化）。</p>
 */
@Data
@Schema(description = "访问监控日志视图对象")
public class EcAccessMonitorLogVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "命中的配置ID")
    private Long configId;

    @Schema(description = "来源：renderer/main")
    private String source;

    @Schema(description = "地址")
    private String url;

    @Schema(description = "站点名称")
    private String websiteName;

    @Schema(description = "访问者")
    private String visitor;

    @Schema(description = "访问时间")
    private String visitTime;

    @Schema(description = "命中关键词")
    private List<String> keywords;

    @Schema(description = "威胁类型")
    private String threatType;

    @Schema(description = "拦截原因")
    private String reason;

    @Schema(description = "用户动作")
    private String userAction;

    @Schema(description = "创建时间")
    private String createTime;
}
