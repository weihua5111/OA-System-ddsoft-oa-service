package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 采购退货单新增/修改入参（契约 02 卷 §2.1 通用资源 returnOrder / 附录 A.28，
 * 真源 demo/srm-schema.ts retFields）。
 *
 * <p>demo 表单无必填项（忠实复刻）；retNo 缺省按 RET2026+序号 生成，指定则查重；
 * amount 不能为负；status 枚举校验（apply/approved/refunded），缺省 apply。
 * 工作流流转（retWf）由前端 PUT 改 status，后端不做状态机守卫。修改必带 id/version。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerReturnOrderCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    /** 退货单号（缺省系统生成） */
    private String retNo;
    /** 关联采购订单号 */
    private String poNo;
    /** 供应商名称 */
    private String supplier;
    /** 退货事由 */
    private String reason;
    /** 退货金额（万元，不能为负） */
    private BigDecimal amount;
    /** 退货类型（如 退货+红字发票） */
    private String type;
    /** 状态：apply/approved/refunded（缺省 apply） */
    private String status;
    private String remark;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
}