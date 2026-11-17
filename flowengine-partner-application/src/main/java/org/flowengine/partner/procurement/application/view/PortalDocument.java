package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户制度文件项（契约 06 卷 §6.8，附录 A PortalDocument）。
 * 20261117-chenweihua：对外形状无 id；编号/名称/适用范围/生效日期；首页法律法规栏与制度页共用。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class PortalDocument {

    private String no;
    private String name;
    private String scope;
    private String effective;
}