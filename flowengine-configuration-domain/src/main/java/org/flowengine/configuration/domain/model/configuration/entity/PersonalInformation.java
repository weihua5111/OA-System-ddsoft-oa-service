package org.flowengine.configuration.domain.model.configuration.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人信息实体
 * 迁移自 jeespring-framework PersonalInformation
 */
@Data
@Accessors(chain = true)
@TableName("sys_personal_information")
public class PersonalInformation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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

    /** 新建个人信息：落归属与创建审计；更新审计保持 null（由落库填充策略处理） */
    public static PersonalInformation initForCreate(String userId, String homeType, String homeTypeValue,
                                                    String desktopToolStyle) {
        PersonalInformation info = new PersonalInformation();
        info.setUserId(userId);
        info.setHomeType(homeType);
        info.setHomeTypeValue(homeTypeValue);
        info.setDesktopToolStyle(desktopToolStyle);
        info.setCreateBy(userId);
        info.setCreateTime(LocalDateTime.now());
        return info;
    }

    /** 更新首页设置：只改三个展示字段与更新审计，不动归属与创建审计 */
    public void applyHomeSetting(String homeType, String homeTypeValue, String desktopToolStyle, String userId) {
        this.homeType = homeType;
        this.homeTypeValue = homeTypeValue;
        this.desktopToolStyle = desktopToolStyle;
        this.updateBy = userId;
        this.updateTime = LocalDateTime.now();
    }
}
