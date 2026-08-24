package org.flowengine.application.monitor.domain.bo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 监控日志查询对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "监控日志查询对象")
public class MonitorLogBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "日志类型（1访问日志 2操作日志 3异常日志）")
    private Integer logType;

    @Schema(description = "操作用户ID")
    private Long userId;

    @Schema(description = "操作用户名")
    private String userName;

    @Schema(description = "操作状态（0成功 1失败）")
    private Integer status;

    @Schema(description = "请求路径")
    private String url;

    @Schema(description = "请求方式")
    private String requestMethod;

    @Schema(description = "开始时间")
    private Date beginTime;

    @Schema(description = "结束时间")
    private Date endTime;

    @Schema(description = "关键字搜索")
    private String keyword;
}
