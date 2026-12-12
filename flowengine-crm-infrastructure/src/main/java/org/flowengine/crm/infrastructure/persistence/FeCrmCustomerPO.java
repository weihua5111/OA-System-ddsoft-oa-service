package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 客户持久化对象（fe_crm_customer）。
 * 规范 §1.1：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §1.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 *
 * <p>team 是 jsonb 列，用 JsonbTypeHandler 而非 JacksonTypeHandler：
 * 该列以 JSON 文本原样落库，JacksonTypeHandler 会把文本再序列化成 JSON 字符串，
 * 库里存进去的就变成 "\"[...]\"" 这种带转义的字符串而不是数组。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_customer", autoResultMap = true)
public class FeCrmCustomerPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String customerNo;

    private String customerName;

    private String customerType;

    private String source;

    private Integer level;

    private String status;

    private String industry;

    private String scale;

    private String province;

    private String city;

    private String district;

    private String address;

    private String website;

    private String legalPerson;

    private BigDecimal registerCapital;

    private LocalDate establishDate;

    private String taxNo;

    private String bankName;

    private String bankAccount;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String deptName;

    /** 协作人列表 JSON 文本 [{userId, name}] */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String team;

    private String isPublic;

    private String isKey;

    private String protectFlag;

    /** 保护期起始日（开启保护时写入，关闭保护时清空） */
    private LocalDate protectStartDate;

    private LocalDate protectExpireDate;

    /** 1 垃圾客户池成员 */
    private String isTrash;

    /** 客户流失时间（状态变为 lost 的那一刻写入，历史未回填） */
    private LocalDateTime lostTime;

    /**
     * 首联系人姓名（取最早创建的联系人）。
     * 列由迁移 V20261026_08 追加（原型客户列表默认列「首联系人」）。
     */
    private String firstContactName;

    /** 首联系人手机号（原型列表「手机号码」列即取此值） */
    private String firstContactPhone;

    private Integer followupCount;

    private Integer dealCount;

    private BigDecimal totalAmount;

    private LocalDateTime lastFollowupTime;

    private LocalDateTime nextFollowupTime;

    private String remark;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    /** 1 置顶（BP-14：置顶的记录在列表里排最前） */
    private String isTop;

}
