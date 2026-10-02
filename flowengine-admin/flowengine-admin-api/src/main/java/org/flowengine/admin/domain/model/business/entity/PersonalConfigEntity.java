package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置-系统配置 KV 实体
 * 统一承载 /svc/basic 相关配置（system_config/app_logo/register_settings/app_version/device_license）
 * 保存真实落库，读取真实回源，杜绝"假成功"
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_personal_config")
public class PersonalConfigEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 配置键：system_config/app_logo/register_settings/app_version/device_license
     */
    private String configKey;

    /**
     * 配置值 JSON 文本
     */
    private String configValue;

    /**
     * 配置说明
     */
    private String description;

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
}