package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.domain.common.JsonbTextSerializer;
import org.flowengine.crm.domain.enums.CustomerLevelEnum;
import org.flowengine.crm.domain.enums.CustomerStatusEnum;
import org.flowengine.crm.domain.enums.CustomerTypeEnum;
import org.flowengine.crm.domain.support.CrmFlagSerializer;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 客户。
 * 客户是 CRM 的核心主体，is_public 决定它属于「我的客户」还是「公海客户」，
 * is_key 决定是否重点客户，protect_flag 是客户保护位 —— 保护期内禁止转移与删除。
 *
 * <p><b>owner_id 在公海客户上无意义</b>：客户被移入公海后 owner_id 不再代表归属人，
 * 列表查询遇到 is_public='1' 时不能按 owner_id 收敛，否则公海客户对所有人不可见。
 *
 * <p><b>team 落 jsonb 文本而不是关联表</b>：协作人随主记录整体读写，不存在独立生命周期，
 * 单独建表只会带来一次多余的关联查询。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>；表映射在 infrastructure 侧的 FeCrmCustomerPO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmCustomer implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 客户编号，业务唯一 */
    private String customerNo;

    private String customerName;

    /** enterprise 企业客户 / individual 个人客户 */
    private String customerType;

    /** visit 拜访 / phone 电话 / online 线上 / referral 转介绍 / exhibition 展会 / other 其它 */
    private String source;

    /** 客户星级 1~5 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer level;

    /** potential 潜在 / following 跟进中 / active 成交 / lost 流失 */
    private String status;

    private String industry;

    private String scale;

    private String province;

    private String city;

    private String district;

    private String address;

    private String website;

    private String legalPerson;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal registerCapital;

    private LocalDate establishDate;

    private String taxNo;

    private String bankName;

    private String bankAccount;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    /**
     * 协作人列表 JSON 文本 [{userId, name}]。
     *
     * <p>：必须挂 {@link JsonbTextSerializer} ——
     * 库里按 jsonb 文本存，但契约 §2.1 规定的对外形状是数组。
     * 不挂的话出参是一段带引号的 JSON 文本，前端拿到 {@code "[{\"userId\":\"1\"}]"}
     * 这种字符串再 {@code .map()}，直接抛「map is not a function」——
     * 客户详情概况面板的协作人一行整块渲染失败，且控制台零业务报错。
     * 全仓其它 jsonb 文本列（商机 / 订单的 products、team，审批的 formData）都挂了这个序列化器，
     * 只有这里漏了。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String team;

    /** 1 公海客户（owner_id 无意义） */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isPublic;

    /** 1 重点客户 */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isKey;

    /** 1 客户保护中，保护期内禁止转移/删除 */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String protectFlag;

    /**
     * 保护期起始日。
     *
     * <p>：归属记录页签要同时展示「保护起始 / 保护截止」，
     * 而库里原本只有截止日。起始日不能拿「归属变更时间」冒充 ——
     * 保护期是客户自己的属性，该有自己的列。
     * 开启保护时写入（默认为当天），关闭保护时清空。
     */
    private LocalDate protectStartDate;

    /** 保护到期日；为空表示未设到期日 */
    private LocalDate protectExpireDate;

    /**
     * 1 垃圾客户池成员。
     *
     * <p>：原型《业务规则》5「公海中超过 N 天未跟进客户
     * 定时转垃圾客户」与《客户流转与保护核心模型》「领取垃圾客户」「删除（删除至垃圾客户池）」
     * 都要求垃圾客户是一个独立的池，而不是「状态=已流失」的另一种说法 ——
     * 已流失是业务状态，垃圾池是归属状态，两者可以同时存在
     * （一个已流失的客户仍然躺在垃圾池里等人领取）。
     *
     * <p>与 is_public 并列：is_public='1' 是公海，is_trash='1' 是垃圾池，
     * 两者互斥（进垃圾池前先清公海标记，从垃圾池取出时先清本标记）。
     */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isTrash;

    /**
     * 客户流失时间。
     *
     * <p>：状态变成「已流失」的那一刻写入；
     * 历史已流失的客户这一项保持 null —— 没有可靠来源的时间点就不写。
     * 《客户成交率分析》的流失率按月算，缺这一列就只能拿 update_time 冒充。
     */
    private LocalDateTime lostTime;

    /**
     * 首联系人姓名（取最早创建的那个联系人）。
     * 原型客户列表的默认列里有「首联系人」与「手机号码」，
     * 手机号取的是首联系人的手机而不是客户自己的字段 ——
     * fe_crm_contact 没有「首/次要联系人」标记，这两列在客户表上冗余落一份，
     * 列定义见迁移 V20261026_08。
     */
    private String firstContactName;

    /** 首联系人手机号（原型列表「手机号码」列即取此值） */
    private String firstContactPhone;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer followupCount;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer dealCount;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal totalAmount;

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
     * 所在地区（省 + 市 + 区县拼成的展示文本）。
     *
     * <p>：原型的客户列表有一列「所在地区」，
     * 库里却是 province / city / district 三个分列 ——
     * 前端拼一次、导出拼一次，两处拼法很容易不一致（有的页面拼「广东省深圳市」、
     * 有的拼「广东省 深圳市 罗湖区」）。放在领域对象上拼一次，两边拿的是同一个值。
     *
     * <p>三段有空有空时按顺序拼，空段直接跳过，不留多余的分隔符。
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

    /**
     * 枚举取值白名单校验：写入前拦掉契约外的 code，避免库里出现前端无法渲染的脏值。
     * 校验顺序固定为 类型 → 状态 → 星级 → 公海 → 重点 → 保护，多项非法时报第一项。
     */
    public void validateEnums() {
        if (customerType != null && CustomerTypeEnum.ofCode(customerType) == null) {
            throw new ServiceException("客户类型取值不合法");
        }
        if (status != null && CustomerStatusEnum.ofCode(status) == null) {
            throw new ServiceException("客户状态取值不合法");
        }
        if (level != null && !CustomerLevelEnum.isValid(level)) {
            throw new ServiceException("客户星级只能是 1~5");
        }
        if (isPublic != null
                && !CrmFlagSupport.FLAG_ON.equals(isPublic) && !CrmFlagSupport.FLAG_OFF.equals(isPublic)) {
            throw new ServiceException("公海标记只能是 0 或 1");
        }
        if (isKey != null
                && !CrmFlagSupport.FLAG_ON.equals(isKey) && !CrmFlagSupport.FLAG_OFF.equals(isKey)) {
            throw new ServiceException("重点客户标记只能是 0 或 1");
        }
        if (protectFlag != null
                && !CrmFlagSupport.FLAG_ON.equals(protectFlag) && !CrmFlagSupport.FLAG_OFF.equals(protectFlag)) {
            throw new ServiceException("客户保护标记只能是 0 或 1");
        }
    }

    /**
     * 保护期起始日的落定口径（调用方须先设好 protectFlag，再调本方法）。
     *
     * <ul>
     *   <li>关闭保护 → 清空（保护期没了，还留着起始日会让人以为保护期在进行中）；</li>
     *   <li>开启保护且之前就在保护 → 沿用原起始日（保护期是连续的一段，不能每改一次资料就重新计时）；</li>
     *   <li>开启保护且之前没保护 → 默认今天（客户端显式传了以客户端为准）。</li>
     * </ul>
     */
    public LocalDate resolveProtectStart(LocalDate requested) {
        if (!CrmFlagSupport.FLAG_ON.equals(protectFlag)) {
            return null;
        }
        if (requested != null) {
            return requested;
        }
        return protectStartDate != null ? protectStartDate : LocalDate.now();
    }

    /**
     * 客户保护守卫：保护期内禁止移入公海/转移/删除等动作。
     *
     * <p>保护期按「protect_flag='1' 且 protect_expire_date 不早于今天」判定 ——
     * 只写了保护位却没写到期日的记录无法判断窗口是否仍在，
     * 按「未写到期日即不在保护期」处理，避免一条陈旧数据把客户永久锁死。
     *
     * <p>动作名由调用方给出：「不能删除」「不能转移」是不同入口对用户的不同说明，
     * 实体只统一判定，不统一文案。
     */
    public void requireNotProtected(String actionName) {
        if (!CrmFlagSupport.FLAG_ON.equals(protectFlag)) {
            return;
        }
        if (protectExpireDate == null || protectExpireDate.isBefore(LocalDate.now())) {
            return;
        }
        throw new ServiceException("客户处于保护期（至 " + protectExpireDate + "），不能" + actionName);
    }

    /**
     * 维护流失时间：状态变成「已流失」的那一刻记下；
     * 从「已流失」改回其它状态时清掉 —— 客户已经回来了，留着旧时间会让统计继续把它算成流失。
     *
     * <p>历史已流失的客户这一项是 null（无可靠来源），统计时不算进任何月份的流失数。
     *
     * @param beforeStatus 改状态之前的旧状态（调用方在 setStatus 前取好）
     */
    public void applyLostTime(String beforeStatus) {
        if (CustomerStatusEnum.LOST.getCode().equals(status)) {
            if (!CustomerStatusEnum.LOST.getCode().equals(beforeStatus)) {
                lostTime = LocalDateTime.now();
            }
            return;
        }
        if (CustomerStatusEnum.LOST.getCode().equals(beforeStatus)) {
            lostTime = null;
        }
    }

    /**
     * 可删范围校验：管理员也只能清理垃圾客户。
     *
     * <p>公海中的客户还可能被他人领取，删掉等于替别人做了决定；
     * 垃圾客户的口径是两个来源 ——「状态=已流失」（业务上已经没戏了）
     * 与「已移入垃圾客户池」（人为作废），两者都是「留着也没用」的存量。
     */
    public void requireDeletable() {
        boolean lost = CustomerStatusEnum.LOST.getCode().equals(status);
        boolean trashed = CrmFlagSupport.FLAG_ON.equals(isTrash);
        if (!lost && !trashed) {
            throw new ServiceException("只有垃圾客户可以删除，该客户当前状态为「" + statusLabel() + "」");
        }
        if (CrmFlagSupport.FLAG_ON.equals(isPublic)) {
            throw new ServiceException("公海中的客户不可删除");
        }
    }

    /** 状态中文名：报错时给用户看得懂的词，而不是裸 code */
    private String statusLabel() {
        if (status == null) {
            return "未知";
        }
        CustomerStatusEnum statusEnum = CustomerStatusEnum.ofCode(status);
        return statusEnum == null ? status : statusEnum.getLabel();
    }

    public String getRegion() {
        StringBuilder builder = new StringBuilder();
        appendRegionPart(builder, province);
        appendRegionPart(builder, city);
        appendRegionPart(builder, district);
        return builder.toString();
    }

    /**
     * 未跟进天数。
     *
     * <p>：原型的客户列表有一列「未跟进天数」，
     * 它是「距上次跟进过了多少天」算出来的，不是库里的一列 ——
     * 放在这里算，表格与导出文件里的数字必然一致。
     *
     * <p>从未跟进过时以创建时间为起点算；
     * 连创建时间都没有（理论上不可能）时返回 0 而不是 null，
     * 因为「未跟进天数」为空会让用户以为是数据缺失。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    public Integer getNoFollowupDays() {
        LocalDateTime since = lastFollowupTime != null ? lastFollowupTime : createTime;
        if (since == null) {
            return 0;
        }
        long days = java.time.Duration.between(since, LocalDateTime.now()).toDays();
        return (int) Math.max(days, 0);
    }

    /** 拼一段地区文本，空段跳过 */
    private void appendRegionPart(StringBuilder builder, String part) {
        if (part == null || part.isBlank()) {
            return;
        }
        if (!builder.isEmpty()) {
            builder.append(' ');
        }
        builder.append(part);
    }
}
