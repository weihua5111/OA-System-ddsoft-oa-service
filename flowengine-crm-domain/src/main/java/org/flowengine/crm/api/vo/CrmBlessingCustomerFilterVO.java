package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 自动祝福的「客户属性」筛选条件（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《自动祝福功能设置》的六个下拉 ——
 * 客户状态 / 客户类型 / 客户星级 / 客户来源 / 企业规模 / 关注状态。
 *
 * <p><b>全部为 null 表示不限</b>（原型自己的口径：「以上条件留空表示不限」）。
 */
@Data
@Schema(description = "自动祝福客户属性筛选条件")
public class CrmBlessingCustomerFilterVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "客户状态")
    private String customerStatus;

    @Schema(description = "客户类型")
    private String customerType;

    @Schema(description = "客户星级")
    private String customerLevel;

    @Schema(description = "客户来源")
    private String customerSource;

    @Schema(description = "企业规模")
    private String customerScale;

    @Schema(description = "关注状态")
    private String customerFocus;
}
