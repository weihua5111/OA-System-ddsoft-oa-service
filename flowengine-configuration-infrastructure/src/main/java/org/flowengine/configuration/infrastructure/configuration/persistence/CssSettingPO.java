package org.flowengine.configuration.infrastructure.configuration.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** sys_css_setting 持久化对象（M4 configuration 批：表映射注解只允许出现在基础设施侧，delFlag 保持原实体 Integer 口径）。 */
@Data
@Accessors(chain = true)
@TableName("sys_css_setting")
public class CssSettingPO {

    /** 皮肤ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 皮肤名称 */
    private String name;

    /** 生效用户列表（JSON 数组文本） */
    private String useMemberList;

    /** 生效部门列表（JSON 数组文本） */
    private String departmentList;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private Integer delFlag;

    /** 租户编号 */
    private String tenantCode;
}
