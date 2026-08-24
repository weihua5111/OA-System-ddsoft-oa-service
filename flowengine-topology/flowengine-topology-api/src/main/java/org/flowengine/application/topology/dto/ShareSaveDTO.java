package org.flowengine.application.topology.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260417-拓扑图分享请求DTO
 */
@Data
public class ShareSaveDTO {

    /** 主键ID（更新时传入） */
    private Long id;

    /** 拓扑图ID */
    @NotNull(message = "拓扑图ID不能为空")
    private Long topologyId;

    /** 分享类型：1-内部只查看 2-内部可编辑 3-外部只查看 4-外部可编辑 */
    @NotBlank(message = "分享类型不能为空")
    private String shareType;

    /** 分享有效期开始时间 */
    private LocalDateTime validStartTime;

    /** 分享有效期结束时间 */
    private LocalDateTime validEndTime;

    /** 是否需要密码：0-否 1-是 */
    private String needPassword;

    /** 访问密码 */
    private String accessPassword;

    /** 外部人员手机号列表（逗号分隔） */
    private String sharePhones;

    /** 备注 */
    private String remark;
}
