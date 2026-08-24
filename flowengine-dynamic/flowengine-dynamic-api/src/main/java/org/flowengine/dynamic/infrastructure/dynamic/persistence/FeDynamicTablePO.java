package org.flowengine.dynamic.infrastructure.dynamic.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260328-陈伟华-动态表配置实体
 */
@Data
@TableName("fe_dynamic_table")
public class FeDynamicTablePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 显示名称 */
    private String showName;

    /** 表标识(英文) */
    private String signName;

    /** 分类 */
    private Integer type;

    /** 生成新建表单 */
    private Integer createForm;

    /** 是否导出 */
    private Integer export;

    /** 显示排序 */
    private Integer showSort;

    /** 显示新建 */
    private Integer showNewCreate;

    /** 打开方式 */
    private Integer openMode;

    /** 显示操作 */
    private Integer showOption;

    /** 批量导入 */
    private Integer batchImport;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    /** 字段列表 */
    @TableField(exist = false)
    private List<FeDynamicAttributePO> attributeList;

    /** 按钮列表 */
    @TableField(exist = false)
    private List<FeDynamicButtonPO> buttonList;
}
