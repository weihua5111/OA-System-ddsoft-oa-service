package org.flowengine.oaproject.controller.task.dto;

import lombok.Data;
import org.flowengine.oaproject.task.domain.model.CollabTaskStatusConfig;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 状态工作流配置保存请求体（P2-02）。
 *
 * <p>字段集与 CollabTaskStatusConfigPO 逐字一致（名称/类型/顺序），无任何 Jackson 注解，
 * JSON 契约等价由 TaskConfigPoDtoJsonEquivalenceTest 锁定。实现领域接口使应用服务
 * 签名零改动；非 PO 实例的落库转换由 infrastructure 适配器承担。
 */
@Data
public class CollabTaskStatusConfigDTO implements CollabTaskStatusConfig, Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long projectId;

    private Integer statusCode;

    private String statusName;

    private Integer sortOrder;

    private String transitions;

    private Integer enabled;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String tenantId;
}