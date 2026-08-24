package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统区域Domain实体
 * 参照oa-jees… Area实体
 */
@Data
@TableName("sys_area")
public class SysAreaEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("area_id")
    private Long areaId;

    /** 父区域ID */
    private Long parentId;

    /** 父区域ID列表 */
    private String ancestors;

    /** 区域名称 */
    private String areaName;

    /** 显示顺序 */
    private Integer orderNum;

    /** 区域编码 */
    private String areaCode;

    /** 区域级别 */
    private String areaLevel;

    /** 区域类型（1=省，2=市，3=区县） */
    private String areaType;

    /** 区域状态（0=正常，1=停用） */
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

    // ==================== 树形结构字段（非数据库列） ====================

    /** 父区域对象（非数据库字段） */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private SysAreaEntity parent;

    /** 子区域列表（非数据库字段） */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private List<SysAreaEntity> children;

    // ==================== 区域类型常量 ====================
    public static final String AREA_TYPE_PROVINCE = "1";  // 省
    public static final String AREA_TYPE_CITY = "2";       // 市
    public static final String AREA_TYPE_DISTRICT = "3";    // 区县
    // ==================== 状态常量 ====================
    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";
}
