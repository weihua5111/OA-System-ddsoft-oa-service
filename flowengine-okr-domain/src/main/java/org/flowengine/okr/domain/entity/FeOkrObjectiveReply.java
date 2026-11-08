package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261107-chenweihua
 * OKR 目标回复（fe_okr_objective_reply）。
 *
 * <p>一条回复同时承载「工作汇报」与「进展状态」：内容、附件、完成情况、相关目标。
 * 附件不建独立表，落 attach_json 文本列（JSON 数组 [{name,url}]）——
 * 回复附件不可变、无按附件反查需求，建表只会多一层 join。
 *
 * <p>replierName 与 relatedObjectiveTitle 都是<b>仅内存</b>字段，不落库：
 * 用户昵称由 @Translation 走用户缓存翻译；相关目标标题由服务层批量回填，
 * 避免在 OKR 侧冗余存一份会在改名后不一致的副本。
 */
@Data
@Accessors(chain = true)
public class FeOkrObjectiveReply implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 被回复的目标 id，对齐 fe_okr_objective.id */
    private Long objectiveId;

    /** 回复内容（纯文本/富文本 HTML 由前端决定，后端只做长度校验） */
    private String content;

    /** 附件 JSON 数组：[{"name":"文件名","url":"访问路径"}]，可空 */
    private String attachJson;

    /** 完成情况：not_started / in_progress / overdue / completed */
    private String completeStatus;

    /** 相关目标 id，可空 */
    private Long relatedObjectiveId;

    /**
     * 回复人昵称（展示字段，<b>无对应表列</b>）。
     * 20261107-chenweihua：与 FeOkrObjective.ownerName 同口径，走 @Translation 命中用户缓存，
     * 列表全量返回也不会产生 N+1。
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String replierName;

    /** 相关目标标题（仅内存，服务层批量回填） */
    private transient String relatedObjectiveTitle;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
