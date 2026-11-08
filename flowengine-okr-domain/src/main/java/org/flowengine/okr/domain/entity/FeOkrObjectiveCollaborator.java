package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261107-chenweihua
 * OKR 目标协作人（fe_okr_objective_collaborator）。
 *
 * <p>协作人是「只读可见」而非共同负责人：目标依旧只有一个 owner（多人共责等于无人负责），
 * 协作人只参与讨论（回复）并能在列表/树/详情里看到该目标。
 *
 * <p>用独立关联表而不是在目标上加 CSV 列：可见性收窄需要按 user_id 反查
 * 「我参与了哪些目标」，CSV 列无法建索引，几十万目标时只能全表扫。
 */
@Data
@Accessors(chain = true)
public class FeOkrObjectiveCollaborator implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 目标 id，对齐 fe_okr_objective.id */
    private Long objectiveId;

    /** 协作人用户 id，对齐 sys_user.user_id */
    private Long userId;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
