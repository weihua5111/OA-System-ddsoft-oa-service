package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 伙伴主档持久化对象（fe_partner）。
 * 契约 00 卷：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 *
 * <p><b>roles/tagIds/categoryIds 是 text 列</b>（契约 00 卷 §4：partner 的 JSON 一律 text，不是 jsonb）——
 * 纯 String 承接，不挂任何 TypeHandler，JSON 文本原样落库。
 *
 * <p><b>@Version 启用全局乐观锁拦截器</b>（MybatisPlusConfig 已挂 OptimisticLockerInnerInterceptor）：
 * updateById 自动 WHERE version=原值 且 SET version=原值+1，冲突时影响行数为 0。
 * crm 的 PO 没有挂 @Version（它的版本冲突由服务层自行比对），partner 从建域起就用框架拦截器，
 * 避免「查-改-写」窗口里的并发覆盖。
 *
 * <p>审计列 create_by/update_by 是 varchar(64)（契约 00 卷公共列），存登录账号字符串，
 * 与 crm 的 bigint 口径不同，由应用服务显式写入。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner")
public class FePartnerPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String partnerNo;

    private String name;

    private String shortName;

    private String creditCode;

    private String legalPerson;

    /** 注册资本，单位万元 */
    private BigDecimal registerCapital;

    private LocalDate establishDate;

    private String industry;

    private String scale;

    private String province;

    private String city;

    private String address;

    private String website;

    private String status;

    private String source;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String deptName;

    /** 角色列表 JSON 文本 [{type, grade, status, qualifiedDate, isTemporary?, expireDate?}] */
    private String roles;

    /** 标签 id 数组 JSON 文本 */
    private String tagIds;

    /** 分类 id 数组 JSON 文本 */
    private String categoryIds;

    /** 最后跟进时间（系统维护） */
    private LocalDateTime lastFollowTime;

    /** 年度合作金额，单位万元 */
    private BigDecimal annualAmount;

    /** 风险评分 0~100 */
    private Integer riskScore;

    /** 银行账号（敏感字段，迁移 26 新增列；变更走 sensitiveChange 双人复核+冷静期） */
    private String bankAccount;

    private String remark;

    private String delFlag;

    private String tenantId;

    /** 乐观锁版本号：新建置 1，updateById 自动 +1 */
    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}