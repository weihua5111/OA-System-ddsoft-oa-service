package org.flowengine.appbusiness.persistence.oa.menu.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA菜单类型持久化对象
 * 已从 flowengine-application 迁移至 flowengine-business-infrastructure
 * @author ChenWeihua
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_oa_menu_type")
public class OaMenuTypePO extends BaseEntityPO {

    /** 类型ID */
    @TableId(value = "type_id", type = IdType.AUTO)
    private Long typeId;

    /** 类型名称 */
    @TableField("type_name")
    private String typeName;

    /** 类型编码 */
    @TableField("type_code")
    private String typeCode;

    /** 类型图标 */
    @TableField("icon")
    private String icon;

    /** 是否默认选中 */
    @TableField("is_default")
    private Boolean isDefault;

    /** 排序号 */
    @TableField("sort")
    private Integer sort;

    /** 创建者 */
    @TableField("create_by")
    private String createBy;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField("update_by")
    private String updateBy;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 删除标记 */
    @TableField("del_flag")
    @TableLogic
    private Boolean delFlag;

    /** 备注 */
    @TableField("remark")
    private String remark;
}
