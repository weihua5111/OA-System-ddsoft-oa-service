package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 变更留痕追加入参（只增不改不删，hr_change_log，前端 HrChangeLog）。
 * 20261117-chenweihua：before/after 映射实体 beforeValue/afterValue 列（避开保留字）；
 * operator/IP/时间由服务端取登录态与请求上下文，不接受客户端入参（防伪造留痕）。
 */
@Data
public class HrChangeLogCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 实体类型（employee / onboarding / contract 等，必填） */
    private String entity;

    /** 实体 id（必填） */
    private Long entityId;

    /** 实体名称（冗余展示） */
    private String entityName;

    /** 变更字段名 */
    private String field;

    /** 变更前值（契约 before 字段；敏感字段写入侧掩码） */
    private String before;

    /** 变更后值（契约 after 字段） */
    private String after;

    /** 来源单据标识（单号/id） */
    private String sourceDoc;

    /** 备注 */
    private String remark;
}