package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 阻塞项。
 * 20261010-chenweihua：事件性负面信号，与打卡（周期性正面汇报）生命周期完全不同——
 * 阻塞可跨周存在，打卡每周重置，两者不能合并到一张表。
 *
 * <p>escalated 标记是否已升级：升级后进入上级的风险看板（方案 §4 M5）。
 * 单独成列而非靠 escalate_to 是否为空推断——升级后可能被撤回，撤回时清空 escalate_to
 * 会让「曾经升级过」这段历史消失，而这段历史正是复盘时要看的。
 */
@Data
@Accessors(chain = true)
public class FeOkrBlocker implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long keyResultId;

    private Long objectiveId;

    private Long cycleId;

    private String title;

    private String description;

    private String blockerType;

    /** low / medium / high / critical */
    private String severity;

    /** open / resolving / resolved / closed */
    private String status;

    /** 1 已升级 */
    private String escalated;

    private Long escalateTo;

    private LocalDateTime escalateTime;

    private String resolveDesc;

    private Long ownerId;

    /** 负责人姓名（展示字段，无表列，由 owner_id 翻译而来，口径见 FeOkrObjective#ownerName） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    private Long deptId;

    private LocalDate dueDate;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
