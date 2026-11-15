package org.flowengine.partner.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴角色项（fe_partner.roles JSON 数组的元素，契约 01 卷 §1.2）。
 * 20261115-chenweihua：一个伙伴可同时拥有多个角色（供应商/经销商/…），
 * <b>每个角色带自己的 grade</b>（按角色独立评级），调级走 POST /partner/info/role/grade。
 *
 * <p>日期用 String（yyyy-MM-dd）：与主档同口径，格式不依赖 Jackson 全局日期配置。
 */
@Data
public class PartnerRoleItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** partner_role_type 枚举：supplier/dealer/service/agent/isv/outsourcer/strategic */
    private String type;

    /** partner_grade 枚举：A~E */
    private String grade;

    /** partner_role_status 枚举：active/suspended */
    private String status;

    /** 资格取得日期，yyyy-MM-dd */
    private String qualifiedDate;

    /** 是否临时角色 */
    private Boolean isTemporary;

    /** 临时角色到期日，yyyy-MM-dd */
    private String expireDate;
}