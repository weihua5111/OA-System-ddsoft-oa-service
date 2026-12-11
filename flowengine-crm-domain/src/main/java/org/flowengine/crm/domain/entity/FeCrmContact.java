package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.domain.support.CrmFlagSerializer;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 联系人。
 * 联系人是挂在客户下的自然人，一个客户可以有多个联系人。
 *
 * <p><b>customer_name 是冗余列</b>：联系人列表要显示客户名，若每次回查 fe_crm_customer
 * 就是典型 N+1；写入时冗余落库、读取时直接取冗余列。
 */
@Data
@Accessors(chain = true)
public class FeCrmContact implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 联系人编号 */
    private String contactNo;

    private String contactName;

    /** male 男 / female 女 */
    private String gender;

    private LocalDate birthday;

    private String position;

    /**
     * 联系人角色（决策人 / 影响者 / 使用者 / 信息提供者…）。
     *
     * 原型的联系人列表有一列「角色」，
     * 它是销售判断「这个人能不能拍板」的依据 —— 库里原本没有这一列，
     * 页面上只能画一列空的。列定义见迁移 V20261026_09。
     */
    private String role;

    /**
     * 最后联系时间。
     *
     * 原型的联系人列表有一列「最后联系」。
     * CRM 的跟进记录是挂在客户 / 线索 / 商机 / 订单上的，联系人自己名下没有跟进流水，
     * 所以这一列由业务动作（拨打 / 短信 / 写跟进）回写，不由统计推导 ——
     * 推导出来的数字会是「客户的最后跟进时间」，那是另一件事。
     */
    private LocalDateTime lastContactTime;

    private String phone;

    private String wechat;

    private String email;

    /**
     * 固定电话 / 传真号码 / QQ 号码 / 所在地区 / 详细地址。
     *
     * <p>：原型《联系人详情》的概况信息列了 14 个字段，
     * 这五个此前表上根本没有 —— 页面上只能画一排写死的「—」。
     * 列定义见迁移 V20261102_01。
     */
    private String tel;

    private String fax;

    private String qq;

    private String region;

    private String address;

    /**
     * 下次跟进时间。
     *
     * <p>：联系人卡片上要显示「下次跟进」，
     * 此前这一位只能写死显示「—」。它由写跟进 / 编辑表单维护，
     * 不是从跟进记录统计出来的 —— 统计出来的是「最后跟进时间」，那是另一件事。
     */
    private LocalDateTime nextFollowupTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 冗余的客户名称，列表直接取用，避免回查 */
    private String customerName;

    /** 1 关键联系人 */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isKey;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String remark;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /**
     * 枚举取值白名单校验：写入前拦掉契约外的 code。
     * 联系人当前只有「关键联系人」一个标志位需要校验。
     */
    public void validateEnums() {
        if (isKey != null
                && !CrmFlagSupport.FLAG_ON.equals(isKey) && !CrmFlagSupport.FLAG_OFF.equals(isKey)) {
            throw new ServiceException("关键联系人标记只能是 0 或 1");
        }
    }

    /**
     * 冗余客户名以客户主数据为准：客户改名后联系人列表不应留着旧名字。
     * 客户为 null（尚未归属客户）时保留入参带来的客户名，不做覆盖。
     *
     * @param customer 调用方按 customerId 查出的客户主数据，可为 null
     */
    public void applyCustomerName(FeCrmCustomer customer) {
        if (customer != null) {
            this.customerName = customer.getCustomerName();
        }
    }
}
