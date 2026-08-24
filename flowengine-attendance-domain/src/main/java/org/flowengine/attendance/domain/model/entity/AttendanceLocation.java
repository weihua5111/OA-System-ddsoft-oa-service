package org.flowengine.attendance.domain.model.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤地点聚合根
 */
@Getter
@Setter
public class AttendanceLocation {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 地点名称
     */
    private String locName;

    /**
     * 详细地址
     */
    private String address;

    /**
     * 经度
     */
    private Double longitude;

    /**
     * 纬度
     */
    private Double latitude;

    /**
     * 打卡范围（米）
     */
    private Integer checkRadius;

    /**
     * 是否允许范围外打卡（0-否 1-是）
     */
    private String allowOutside;

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 删除标志（0-正常 1-删除）
     */
    private String delFlag;

    /**
     * 备注
     */
    private String remark;

    /**
     * 关联用户列表
     */
    private List<AttendanceUser> userList;
}