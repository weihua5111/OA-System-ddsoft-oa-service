package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 公司配置实体
 * 存储公司信息、第三方同步配置等
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_company_config")
public class CompanyConfigEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 公司名称
     */
    private String companyName;

    /**
     * 公司简称
     */
    private String shortName;

    /**
     * 统一社会信用代码
     */
    private String creditCode;

    /**
     * 法人代表
     */
    private String legalPerson;

    /**
     * 联系电话
     */
    private String contactPhone;

    /**
     * 公司地址
     */
    private String address;

    /**
     * 公司Logo
     */
    private String logo;

    /**
     * 公司描述
     */
    private String description;

    /**
     * 是否启用同步，0-禁用，1-启用
     */
    private String syncEnabled;

    /**
     * 第三方ID
     */
    private String thirdPartyId;

    /**
     * 第三方KEY
     */
    private String thirdPartyKey;

    /**
     * 第三方Secret
     */
    private String thirdPartySecret;

    /**
     * 第三方API地址
     */
    private String thirdPartyUrl;

    /**
     * 备注
     */
    private String remark;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 状态：0-禁用，1-启用
     */
    private String status;

    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 创建者
     */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志，0-未删除，1-已删除
     */
    @TableLogic
    private String delFlag;

    /**
     * 乐观锁版本
     */
    @Version
    private Integer version;
}

