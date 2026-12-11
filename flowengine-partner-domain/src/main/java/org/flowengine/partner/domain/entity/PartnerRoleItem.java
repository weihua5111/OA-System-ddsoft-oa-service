package org.flowengine.partner.domain.entity;

import lombok.Data;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 伙伴角色项（fe_partner.roles JSON 数组的元素，契约 01 卷 §1.2）。
 * 一个伙伴可同时拥有多个角色（供应商/经销商/…），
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

    // ==================== 领域规则（原主档应用服务私有方法，行为与文案逐字不变） ====================

    /** 角色日期格式：yyyy-MM-dd，资格日期与到期日同口径 */
    private static final DateTimeFormatter ROLE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 角色日期校验：先资格日期后到期日，顺序不可换；空白视为未填跳过，解析前 trim */
    public void validateDates() {
        validateDate(qualifiedDate, "角色资格日期");
        validateDate(expireDate, "角色到期日");
    }

    private static void validateDate(String value, String label) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        try {
            LocalDate.parse(value.trim(), ROLE_DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }
}