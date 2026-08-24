package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统字典类型Domain实体
 * 参照oa-jees… Dict实体
 */
@Data
@TableName("sys_dict_type")
public class SysDictTypeEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("dict_id")
    private Long dictId;

    /** 字典名称 */
    private String dictName;

    /** 字典类型 */
    private String dictType;

    /** 状态（0=正常，1=停用） */
    private String status;

    /** 删除标志（0=存在，1=删除） */
    private String delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    // ==================== 状态常量 ====================
    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";
}
