package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.enums.CustomerLevelEnum;
import org.flowengine.crm.domain.enums.CustomerStatusEnum;
import org.flowengine.crm.domain.enums.CustomerTypeEnum;
import org.flowengine.crm.domain.enums.LeadStatusEnum;
import org.flowengine.crm.domain.support.CrmFlagSerializer;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CRM 销售线索。
 * 线索是「还不完整的客户」，转客户后不允许再回到跟进态 ——
 * converted_customer_id 一旦回填就代表主体已迁移到 fe_crm_customer，
 * 再改回去会出现两份主体各自演进、数据无法合并的分裂状态。
 */
@Data
@Accessors(chain = true)
public class FeCrmLead implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 线索编号，业务唯一 */
    private String leadNo;

    private String leadName;

    /** 线索所属的客户名称（线索阶段允许为空） */
    private String customerName;

    /** visit 拜访 / phone 电话 / online 线上 / referral 转介绍 / exhibition 展会 / other 其它 */
    private String source;

    /** new 新线索 / following 跟进中 / converted 已转客户 / invalid 无效 */
    private String status;

    /** 线索星级 1~5 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer level;

    private String contactName;

    private String contactPhone;

    private String contactEmail;

    /**
     * 尊称 / 角色 / 部门职务 / 固定电话 / 传真 / 微信 / QQ。
     *
     * <p>：原型《线索详情》的概况信息列了 13 个字段，
     * 这七个此前表上根本没有 —— 页面上只能画一排写死的「—」。
     * 列定义见迁移 V20261102_01。
     */
    private String honorific;

    private String role;

    private String position;

    private String tel;

    private String fax;

    private String wechat;

    private String qq;

    private String industry;

    private String city;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 1 公共线索（owner_id 无意义） */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isPublic;

    /** 转客户后回填的目标客户主键 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long convertedCustomerId;

    /** 转客户时间 */
    private LocalDateTime convertTime;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer followupCount;

    private LocalDateTime lastFollowupTime;

    private LocalDateTime nextFollowupTime;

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
     * 未跟进天数。
     *
     * <p>：原型的线索列表有一列「未跟进天数」，
     * 它是「距上次跟进过了多少天」算出来的，不是库里的一列 ——
     * 放在这里算，表格与导出文件里的数字必然一致。
     *
     * <p>从未跟进过时以创建时间为起点算；连创建时间都没有时返回 0 而不是 null，
     * 因为「未跟进天数」为空会让用户以为是数据缺失。
     */
    /**
     * 1 置顶。
     *
     * <p>：原型《客户列表》《销售线索》《公共线索》《全部商机》
     * 《全部订单》《回款管理》《公海客户》《垃圾客户》的行内动作与底栏「更多操作」里都有
     * 「置顶 / 置顶记录」，此前因库里没有对应字段只能如实提示「后端未接入」。
     * 现在补上 is_top 标记列：置顶的记录在列表里排最前（与 is_key 重点客户同性质的标志位）。
     */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isTop;

    /** 客户编号前缀（转客户时生成新客户编号用） */
    private static final String CUSTOMER_NO_PREFIX = "KH";

    /** 协作人列表的初始值：空数组而不是 null，前端无需判空 */
    private static final String EMPTY_TEAM = "[]";

    /**
     * 枚举取值白名单校验：写入前拦掉契约外的 code，避免库里出现前端无法渲染的脏值。
     * 校验顺序固定为 状态 → 星级 → 公海，多项非法时报第一项。
     */
    public void validateEnums() {
        if (status != null && LeadStatusEnum.ofCode(status) == null) {
            throw new ServiceException("线索状态取值不合法");
        }
        if (level != null && !CustomerLevelEnum.isValid(level)) {
            throw new ServiceException("线索星级只能是 1~5");
        }
        if (isPublic != null
                && !CrmFlagSupport.FLAG_ON.equals(isPublic) && !CrmFlagSupport.FLAG_OFF.equals(isPublic)) {
            throw new ServiceException("公共线索标记只能是 0 或 1");
        }
    }

    /**
     * 创建时公海标记的落定口径。
     *
     * <p>归属口径看的是「有没有指定归属人」，所以判的是入参 requestedOwnerId，
     * 不是后面用当前登录人兜底后的 owner_id —— 忘了选归属的线索若还私藏着就永远没人认领。
     * 显式传了 requestedPublic=true 的以入参为准：「直接放进公共线索」是合法业务动作，
     * 不能因为调用方顺手填了归属人就被改写成私有线索。
     */
    public static String resolveCreatePublicFlag(Long requestedOwnerId, Boolean requestedPublic) {
        return requestedOwnerId == null || Boolean.TRUE.equals(requestedPublic)
                ? CrmFlagSupport.FLAG_ON : CrmFlagSupport.FLAG_OFF;
    }

    /**
     * 转客户守卫：已转客户的线索不允许再次转 —— 主体已经迁移，
     * 再转一次会造出第二个内容相近的客户，两份主体的跟进与成交额就此分裂。
     */
    public void requireConvertible() {
        if (LeadStatusEnum.CONVERTED.getCode().equals(status)) {
            throw new ServiceException("该线索已转客户，不能重复转换");
        }
    }

    /** 领取守卫：只有公共线索才能被领取。 */
    public void requireClaimable() {
        if (!CrmFlagSupport.FLAG_ON.equals(isPublic)) {
            throw new ServiceException("该线索不是公共线索，无法领取");
        }
    }

    /**
     * 归属变更（领取 / 转移共用）：写入归属三件套并把线索移出公共池 ——
     * 有了明确归属人就不该继续被重复领取。名称 / 部门按入参原样写入（含 null）。
     */
    public void applyOwnerChange(Long ownerId, String ownerName, Long deptId) {
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.deptId = deptId;
        this.isPublic = CrmFlagSupport.FLAG_OFF;
    }

    /**
     * 标记已转客户：置 converted 终态并回填转换痕迹。
     *
     * @param customerId 新建客户的主键
     * @return 转换前的旧状态（供调用方落操作流水）
     */
    public String markConverted(Long customerId) {
        String oldStatus = this.status;
        this.status = LeadStatusEnum.CONVERTED.getCode();
        this.convertedCustomerId = customerId;
        this.convertTime = LocalDateTime.now();
        return oldStatus;
    }

    /**
     * 线索转客户时派生出的新客户（纯派生，不落库）。
     *
     * <p>新客户的归属沿用线索归属：跟进这条线索的人继续负责这个客户，
     * 中间换人会让刚积累的跟进上下文断掉。客户名缺省回落线索名，
     * 类型固定企业、状态固定潜在（转化只代表主体成立，不代表已成交），
     * 聚合计数与金额由系统初始化为零，转换痕迹之外的标志位一律关闭。
     */
    public FeCrmCustomer toNewCustomer() {
        FeCrmCustomer customer = new FeCrmCustomer();
        customer.setCustomerNo(CUSTOMER_NO_PREFIX + SnowflakeIdUtils.nextIdStr());
        customer.setCustomerName(StringUtils.isBlank(customerName) ? leadName : customerName);
        customer.setCustomerType(CustomerTypeEnum.ENTERPRISE.getCode());
        customer.setSource(source);
        customer.setLevel(level == null ? CustomerLevelEnum.LEVEL_3.getCode() : level);
        // 契约未定义转客户后的客户状态，沿用 DDL 默认的「潜在客户」
        customer.setStatus(CustomerStatusEnum.POTENTIAL.getCode());
        customer.setIndustry(industry);
        customer.setCity(city);
        customer.setOwnerId(ownerId);
        customer.setOwnerName(ownerName);
        customer.setDeptId(deptId);
        customer.setTeam(EMPTY_TEAM);
        customer.setIsPublic(CrmFlagSupport.FLAG_OFF);
        customer.setIsKey(CrmFlagSupport.FLAG_OFF);
        customer.setProtectFlag(CrmFlagSupport.FLAG_OFF);
        customer.setFollowupCount(0);
        customer.setDealCount(0);
        customer.setTotalAmount(BigDecimal.ZERO);
        customer.setRemark(remark);
        customer.setDelFlag(CrmFlagSupport.FLAG_OFF);
        return customer;
    }

    @JsonSerialize(using = CrmNumberSerializer.class)
    public Integer getNoFollowupDays() {
        LocalDateTime since = lastFollowupTime != null ? lastFollowupTime : createTime;
        if (since == null) {
            return 0;
        }
        long days = java.time.Duration.between(since, LocalDateTime.now()).toDays();
        return (int) Math.max(days, 0);
    }
}
