package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 项目公开信息内联形状（契约 06 卷 §6.6，附录 A）：code/name/categoryName。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class ProjectPublicInfo {

    private String code;
    private String name;
    private String categoryName;
}