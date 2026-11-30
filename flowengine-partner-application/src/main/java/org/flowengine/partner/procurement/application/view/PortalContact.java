package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户联系方式（契约 06 卷 §6.8，附录 A PortalContact）。
 * 单行配置；演示为占位信息，生产由后台配置。
 *
 */
@Data
@Accessors(chain = true)
public class PortalContact {

    private String hotline;
    private String email;
    private String address;
    private String hours;
    private String note;
}