package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统字典数据Domain实体
 * 参照oa-jees… DictData实体
 */
@Data
@TableName("sys_dict_data")
public class SysDictDataEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("dict_code")
    private Long dictCode;

    /** 字典排序 */
    private Integer dictSort;

    /** 字典标签 */
    private String dictLabel;

    /** 字典键值 */
    private String dictValue;

    /** 字典类型 */
    private String dictType;

    /** 样式属性（如：primary、success、danger等） */
    private String cssClass;

    /** 表格回显样式 */
    private String listClass;

    /** 是否默认（Y=是，N=否） */
    private String isDefault;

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
