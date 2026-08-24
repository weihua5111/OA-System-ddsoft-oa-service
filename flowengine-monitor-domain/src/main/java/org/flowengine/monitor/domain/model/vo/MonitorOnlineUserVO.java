package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 在线用户视图对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "在线用户视图对象")
public class MonitorOnlineUserVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会话ID")
    private String sessionId;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "IP地址")
    private String ip;

    @Schema(description = "登录地点")
    private String location;

    @Schema(description = "浏览器类型")
    private String browser;

    @Schema(description = "操作系统")
    private String os;

    @Schema(description = "登录状态")
    private String status;

    @Schema(description = "登录时间")
    private Date loginTime;

    @Schema(description = "最后访问时间")
    private Date lastAccessTime;

    @Schema(description = "剩余在线时间(秒)")
    private Long remainTime;
}
