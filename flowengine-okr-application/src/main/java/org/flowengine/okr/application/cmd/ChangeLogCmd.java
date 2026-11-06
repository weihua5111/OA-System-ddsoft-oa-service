package org.flowengine.okr.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 变更留痕补记入参（20261104-chenweihua 联调补端点）。
 *
 * <p>正常业务变更由各 ApplicationService 在写操作时自动 record()，
 * 本 Cmd 仅用于「目标放弃、阻塞升级」等非新建操作的<b>手动补记留痕</b>入口。
 *
 * <p>20261106-chenweihua：入参里没有 operator 字段，是刻意的。
 * 留痕的第一要义是「谁做的」，一旦允许客户端自报操作人，
 * 这个字段就变成可伪造的签名——审计价值归零。操作人一律由 Controller 从登录态取。
 * 权限同理独立成组：okr:changelog:add（写）／okr:changelog:list（读），
 * 不再复用只读的 okr:cycle:query。
 */
@Data
public class ChangeLogCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** cycle / objective / key_result / score / blocker */
    private String targetType;

    /** 被变更目标主键 */
    private Long targetId;

    /** 所属周期（可空，周期自身变更时无上级周期） */
    private Long cycleId;

    /** create / update / delete / abandon / status_change / lock / link / unlink */
    private String action;

    /** 变更字段名（整体变更可空） */
    private String fieldName;

    /** 变更前快照 JSON 字符串（可空） */
    private String beforeValue;

    /** 变更后快照 JSON 字符串（可空） */
    private String afterValue;

    /** 变更原因（必填） */
    private String reason;
}
