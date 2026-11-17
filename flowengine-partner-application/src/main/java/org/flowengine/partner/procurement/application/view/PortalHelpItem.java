package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户帮助中心项（契约 06 卷 §6.8，附录 A PortalHelpItem）。
 * 20261117-chenweihua：对外形状无 id；label/desc/link（DB 列 description 对外字段名 desc）。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class PortalHelpItem {

    private String label;
    private String desc;
    private String link;
}