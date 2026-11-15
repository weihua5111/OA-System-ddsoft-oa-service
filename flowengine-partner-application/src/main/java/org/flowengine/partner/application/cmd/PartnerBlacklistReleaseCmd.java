package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 黑名单解禁动作入参（契约 01 卷 §1.3：POST /partner/blacklist/release）。
 * 20261115-chenweihua：{ id, reason }。reason 必填；只有 active 记录可解禁。
 * 解禁不带 version —— 动作内部用存量版本做乐观锁。
 */
@Data
public class PartnerBlacklistReleaseCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 黑名单记录 id */
    private Long id;

    /** 解禁原因（必填） */
    private String reason;
}