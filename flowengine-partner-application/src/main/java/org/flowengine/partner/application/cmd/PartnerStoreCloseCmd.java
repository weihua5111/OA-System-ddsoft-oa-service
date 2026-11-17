package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 门店闭店/重开入参（契约 03 卷 §3.3 POST /partner/channel/store/{id}/close / reopen）。
 * 20261116-chenweihua：门店 id 走路径参数，由控制器 setId 写入；close 原因必填，reopen 不收原因。
 */
@Data
public class PartnerStoreCloseCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 终端门店 id（控制器从路径写入） */
    private Long id;

    /** 闭店原因（close 必填，渠道结构追溯） */
    private String reason;
}
