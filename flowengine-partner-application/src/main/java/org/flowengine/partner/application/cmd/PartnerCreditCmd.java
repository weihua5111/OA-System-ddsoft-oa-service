package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 授信台账新增/修改入参（契约 03 卷通用资源 credit / 附录 A.35）。
 * 20261116-chenweihua：limit 对应表列 credit_limit；金额万元；
 * terms 缺省「月结30」、status 缺省 normal；归属缺省取当前登录人。
 * 授权新建副作用按 partner_id upsert 台账（一伙伴一行，部分唯一索引保证）。
 */
@Data
public class PartnerCreditCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 关联伙伴 id（可空；非空时一伙伴一行） */
    private Long partnerId;

    /** 经销商名称（必填） */
    private String dealer;

    /** 授信额度（万元，缺省 0） */
    private BigDecimal limit;

    /** 已占用（万元，缺省 0） */
    private BigDecimal used;

    /** 账期（缺省「月结30」） */
    private String terms;

    /** credit_status 枚举：normal / warning / blocked（缺省 normal） */
    private String status;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
