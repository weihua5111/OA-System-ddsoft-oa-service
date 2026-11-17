package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 门店档案新增/修改入参（契约 03 卷通用资源 store / 附录 A.47）。
 * 20261116-chenweihua：桥接简化形状，与专项终端门店（channel/store）是两个资源；
 * area 面积㎡；status 缺省 open；归属缺省取当前登录人。
 */
@Data
public class PartnerStoreCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 经销商名称（必填） */
    private String dealer;

    /** 门店名称（必填） */
    private String name;

    /** 城市（必填） */
    private String city;

    /** 面积（㎡，缺省 0） */
    private BigDecimal area;

    /** store_open_status 枚举：open / closed / renovating（缺省 open） */
    private String status;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
