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

/** sys_personal_information 持久化对象（M4 configuration 批：delFlag 保持原实体 Integer 口径）。 */
@Data
@Accessors(chain = true)
@TableName("sys_personal_information")
public class PersonalInformationPO {

    /** ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private String userId;

    /** 首页背景类型 */
    private String homeType;

    /** 首页背景值 */
    private String homeTypeValue;

    /** 桌面工具样式 */
    private String desktopToolStyle;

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
