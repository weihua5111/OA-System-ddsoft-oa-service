package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 门店扩铺入参（契约 03 卷 §3.3 POST /partner/channel/store/{id}/expand）。
 * 20261116-chenweihua：门店 id 走路径参数，由控制器写入服务入参；本 cmd 只收产品线。
 */
@Data
public class PartnerStoreExpandCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 要铺货的产品线（必选，已铺过的拒绝重复扩铺） */
    private String line;
}
