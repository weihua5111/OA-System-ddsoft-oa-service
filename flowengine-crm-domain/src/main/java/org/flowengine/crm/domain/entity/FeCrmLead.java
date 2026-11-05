package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.crm.domain.support.CrmFlagSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 销售线索。
 * 20261026-chenweihua：线索是「还不完整的客户」，转客户后不允许再回到跟进态 ——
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
     * <p>20261102-chenweihua（BP-12）：原型《线索详情》的概况信息列了 13 个字段，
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
     * <p>20261026-chenweihua：原型的线索列表有一列「未跟进天数」，
     * 它是「距上次跟进过了多少天」算出来的，不是库里的一列 ——
     * 放在这里算，表格与导出文件里的数字必然一致。
     *
     * <p>从未跟进过时以创建时间为起点算；连创建时间都没有时返回 0 而不是 null，
     * 因为「未跟进天数」为空会让用户以为是数据缺失。
     */
    /**
     * 1 置顶。
     *
     * <p>20261105-chenweihua（BP-14）：原型《客户列表》《销售线索》《公共线索》《全部商机》
     * 《全部订单》《回款管理》《公海客户》《垃圾客户》的行内动作与底栏「更多操作」里都有
     * 「置顶 / 置顶记录」，此前因库里没有对应字段只能如实提示「后端未接入」。
     * 现在补上 is_top 标记列：置顶的记录在列表里排最前（与 is_key 重点客户同性质的标志位）。
     */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isTop;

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
