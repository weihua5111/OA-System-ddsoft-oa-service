package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 业务类型PO
 *
 * @author 陈伟华
 */
@Data
@TableName("market_business_type")
public class BusinessTypePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 业务类型名称 */
    private String name;

    /** 业务类型编码 */
    private String code;

    /** 图标 */
    private String icon;

    /** 颜色 */
    private String color;

    /** 排序 */
    private Integer sort;

    /** 状态: 0-禁用, 1-启用 */
    private Integer status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-存在, 1-删除 */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
