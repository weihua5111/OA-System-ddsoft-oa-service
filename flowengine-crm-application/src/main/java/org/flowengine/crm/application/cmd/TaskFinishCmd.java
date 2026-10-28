package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 任务完成入参（契约 §4.5 POST /crm/task/{id}/finish）。
 * 20261026-chenweihua：单独一个命令对象而不是复用 TaskCmd ——
 * 复用会把 title / ownerId 等与完成无关的字段一起暴露成可写，
 * 调用方误传就会改掉任务归属。
 */
@Data
public class TaskFinishCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 完成结果 */
    private String result;
}
