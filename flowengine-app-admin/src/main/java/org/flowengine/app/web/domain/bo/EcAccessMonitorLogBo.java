package org.flowengine.app.web.domain.bo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.util.List;

/**
 * 访问监控日志业务对象
 * <p>keywords 前端传字符串数组，入库序列化为 JSON 数组字符串。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "访问监控日志业务对象")
public class EcAccessMonitorLogBo extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "命中的配置ID")
    private Long configId;

    @Schema(description = "来源：renderer/main")
    private String source;

    @NotBlank(message = "地址不能为空")
    @Size(max = 2000, message = "地址长度不能超过2000个字符")
    @Schema(description = "被访问/被拦截的地址")
    private String url;

    @Schema(description = "站点名称")
    private String websiteName;

    @Schema(description = "访问者")
    private String visitor;

    @Schema(description = "访问时间 ISO 字符串，缺省取服务端当前时间")
    private String visitTime;

    @Schema(description = "命中关键词列表")
    private List<String> keywords;

    @Schema(description = "威胁类型：malware/phishing/suspicious/blocked")
    private String threatType;

    @Schema(description = "拦截原因")
    private String reason;

    @Schema(description = "用户动作：blocked/allowed/ignored")
    private String userAction;

    @Schema(description = "地址过滤（查询用）")
    private String urlFilter;

    @Schema(description = "起始日期 yyyy-MM-dd")
    private String startDate;

    @Schema(description = "结束日期 yyyy-MM-dd")
    private String endDate;

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "页码（兼容命名）")
    private Integer pageNo;

    @Schema(description = "每页条数")
    private Integer pageSize;
}
