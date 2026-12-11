package org.flowengine.oaproject.controller.task.dto;

import lombok.Data;
import org.flowengine.oaproject.task.domain.model.CollabTaskForm;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 收集表单保存请求体（P2-15）。
 *
 * <p>字段集与 CollabTaskFormPO 逐字一致（名称/类型/顺序），无任何 Jackson 注解，
 * JSON 契约等价由 TaskConfigPoDtoJsonEquivalenceTest 锁定。实现领域接口使应用服务
 * 签名零改动；非 PO 实例的落库转换由 infrastructure 适配器承担（含自增主键回填）。
 */
@Data
public class CollabTaskFormDTO implements CollabTaskForm, Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    private String token;

    private Long projectId;

    private Integer enabled;

    private String fieldMapping;

    private Long createBy;

    private LocalDateTime createTime;

    private Integer delFlag;

    private String tenantId;
}