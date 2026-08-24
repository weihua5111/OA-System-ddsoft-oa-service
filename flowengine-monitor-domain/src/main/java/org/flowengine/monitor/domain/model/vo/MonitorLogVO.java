package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 系统日志视图对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "系统日志视图对象")
public class MonitorLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "日志ID")
    private Long id;

    @Schema(description = "日志类型，1访问日志 2操作日志 3异常日志")
    private Integer logType;

    @Schema(description = "日志类型名称")
    private String logTypeName;

    @Schema(description = "日志内容")
    private String content;

    @Schema(description = "请求方法")
    private String method;

    @Schema(description = "请求路径")
    private String url;

    @Schema(description = "请求参数")
    private String params;

    @Schema(description = "请求方式")
    private String requestMethod;

    @Schema(description = "操作用户ID")
    private Long userId;

    @Schema(description = "操作用户名")
    private String userName;

    @Schema(description = "操作IP地址")
    private String ip;

    @Schema(description = "操作地点")
    private String location;

    @Schema(description = "操作状态（0成功 1失败）")
    private Integer status;

    @Schema(description = "操作状态名称")
    private String statusName;

    @Schema(description = "错误消息")
    private String errorMsg;

    @Schema(description = "消耗时间(ms)")
    private Long costTime;

    @Schema(description = "用户代理")
    private String userAgent;

    @Schema(description = "操作时间")
    private Date createTime;
}
