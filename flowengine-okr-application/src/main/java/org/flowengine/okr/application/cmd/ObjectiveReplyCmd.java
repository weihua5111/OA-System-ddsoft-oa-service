package org.flowengine.okr.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 20261107-chenweihua
 * 目标回复入参。
 */
@Data
public class ObjectiveReplyCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 被回复的目标 id */
    private Long objectiveId;

    /** 回复内容 */
    private String content;

    /** 附件 JSON 数组文本：[{"name":"文件名","url":"访问路径"}] */
    private String attachJson;

    /** 完成情况：not_started / in_progress / overdue / completed，空则默认未开始 */
    private String completeStatus;

    /** 相关目标 id，可空 */
    private Long relatedObjectiveId;
}
