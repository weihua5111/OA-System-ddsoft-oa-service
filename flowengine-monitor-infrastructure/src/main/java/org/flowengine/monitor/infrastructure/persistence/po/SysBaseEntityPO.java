package org.flowengine.monitor.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 系统基类实体
 * @author ChenWeihua
 */
@Data
@EqualsAndHashCode(callSuper = true)
public abstract class SysBaseEntityPO extends BaseEntityPO {

    /** 删除标志(0-正常 1-删除) */
    @TableField(value = "del_flag")
    protected String delFlag;
}
