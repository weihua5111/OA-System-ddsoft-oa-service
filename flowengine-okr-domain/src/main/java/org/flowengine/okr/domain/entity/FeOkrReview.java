package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 复盘记录。
 * 20261010-chenweihua：四个维度拆列而非一个长文本——学习库检索要按维度召回，
 * 塞进一个 text 里就只能全文模糊匹配，而模糊匹配查不出「哪些团队在『不足』里
 * 都写了跨部门协作不畅」这类结构化问题。
 */
@Data
@Accessors(chain = true)
public class FeOkrReview implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long cycleId;

    private Long objectiveId;

    private Long deptId;

    private String title;

    private String summary;

    /** 做得好 */
    private String goodPoints;

    /** 不足 */
    private String badPoints;

    /** 学到的 */
    private String learnings;

    /** 下季度改进动作 */
    private String nextActions;

    private Long ownerId;

    /** 负责人姓名（展示字段，无表列，由 owner_id 翻译而来，口径见 FeOkrObjective#ownerName） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    /** draft / submitted */
    private String status;

    /** 1 进入学习库全公司可见 */
    private String isShared;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
