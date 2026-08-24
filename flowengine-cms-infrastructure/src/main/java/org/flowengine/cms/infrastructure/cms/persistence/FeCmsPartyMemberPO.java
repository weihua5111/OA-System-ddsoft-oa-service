package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * CMS党员信息持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_party_member")
public class FeCmsPartyMemberPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 用户ID */
    private Long userId;

    /** 姓名 */
    private String name;

    /** 性别 */
    private String gender;

    /** 出生日期 */
    private LocalDateTime birthday;

    /** 民族 */
    private String nation;

    /** 学历 */
    private String education;

    /** 入党日期 */
    private LocalDateTime joinPartyDate;

    /** 身份类型 */
    private String memberType;

    /** 状态 */
    private String status;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}