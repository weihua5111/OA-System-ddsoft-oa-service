package org.flowengine.oaproject.controller.task.dto;

import lombok.Data;
import org.flowengine.oaproject.task.domain.model.CollabTaskView;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 保存视图请求体（P3-08）。
 *
 * <p>字段集与 CollabTaskViewPO 逐字一致（名称/类型/顺序），无任何 Jackson 注解，
 * JSON 契约等价由 TaskConfigPoDtoJsonEquivalenceTest 锁定。实现领域接口使应用服务
 * 签名零改动；非 PO 实例的落库转换由 infrastructure 适配器承担（含自增主键回填）。
 */
@Data
public class CollabTaskViewDTO implements CollabTaskView, Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long userId;

    private String name;

    private String query;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String tenantId;
}