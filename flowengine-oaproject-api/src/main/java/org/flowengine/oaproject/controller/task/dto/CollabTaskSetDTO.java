package org.flowengine.oaproject.controller.task.dto;

import lombok.Data;
import org.flowengine.oaproject.task.domain.model.CollabTaskSet;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务集保存请求体（P2-06）。
 *
 * <p>字段集与 CollabTaskSetPO 逐字一致（名称/类型/顺序），无任何 Jackson 注解，
 * JSON 契约等价由 TaskConfigPoDtoJsonEquivalenceTest 锁定。实现领域接口使应用服务
 * 签名零改动；非 PO 实例的落库转换由 infrastructure 适配器承担（含自增主键回填）。
 */
@Data
public class CollabTaskSetDTO implements CollabTaskSet, Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long projectId;

    private String name;

    private Integer sortOrder;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String tenantId;
}