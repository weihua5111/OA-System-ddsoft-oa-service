package org.flowengine.okr.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 变更留痕补记入参（20261104-chenweihua 联调补端点）。
 *
 * <p>正常业务变更由各 ApplicationService 在写操作时自动 record()，
 * 本 Cmd 仅用于「目标放弃、阻塞升级」等非新建操作的<b>手动补记留痕</b>入口。
 * 不开放给前端自由伪造——权限码与自动留痕共用 {@code okr:cycle:query}。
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

    /** 操作人 id（可空，空则记为系统补记） */
    private Long operatorId;

    /** 操作人姓名（可空） */
    private String operatorName;
}
