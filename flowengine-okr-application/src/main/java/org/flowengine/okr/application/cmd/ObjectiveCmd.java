package org.flowengine.okr.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 目标创建/更新入参。
 * 20261010-chenweihua：projectId 用 Long 对齐 fe_oa_project.id 实际类型（bigint）。
 */
@Data
public class ObjectiveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long cycleId;

    /** 父目标，0 或空表示顶层 */
    private Long parentId;

    private String title;

    private String description;

    private Long ownerId;

    private Long deptId;

    private BigDecimal weight;

    private String objectiveType;

    /** 关联项目 id，bigint */
    private Long projectId;

    private String projectNo;

    private String isPublic;

    /**
     * 目标附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]。
     * 20261107-chenweihua：null = 未传、不修改既有附件；"[]" = 显式清空。
     */
    private String attachJson;

    /**
     * 参与人 JSON 数组：[{"id":"..","name":".."}]。
     * 20261107-chenweihua：null = 未传、不修改既有参与人；"[]" = 显式清空。
     */
    private String participantJson;

    /**
     * 抄送人 JSON 数组：[{"id":"..","name":".."}]。
     * 20261107-chenweihua：null = 未传、不修改既有抄送人；"[]" = 显式清空。
     */
    private String ccJson;

    private Integer sortOrder;

    /** 放弃原因（放弃动作时必填） */
    private String abandonReason;
}
