package org.flowengine.admin.application.business.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 考勤位置配置DTO
 * 前后端对齐 - 适配前端 clock-setting.vue 的 CheckInLocationItem 类型
 *
 * @author FlowEngine对齐开发
 */
@Data
@Accessors(chain = true)
public class CheckInLocationDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 位置信息（JSON字符串，包含经纬度等）
     * 对应前端: position { formattedAddress, longitude, latitude }
     */
    private String locInfos;

    /**
     * 考勤地点名称/地址
     * 对应前端: locAddress
     */
    private String locAddress;

    /**
     * 经度
     * 对应前端: locLng / position.longitude
     */
    private String locLng;

    /**
     * 纬度
     * 对应前端: locLat / position.latitude
     */
    private String locLat;

    /**
     * 考勤范围（米）
     * 对应前端: scope
     */
    private String scope;

    /**
     * 考勤人员名称（显示用）
     * 对应前端: userName
     */
    private String userName;

    /**
     * 允许范围外打卡标志
     * 对应前端: outsideFlag (0-不允许, 1-允许)
     */
    private Integer outsideFlag;

    /**
     * 考勤人员列表
     * 对应前端: checkInUserList [{ user: { id } }]
     */
    private String checkInUserList;

    /**
     * 部门列表（JSON）
     * 对应前端: deptList
     */
    private String deptList;

    /**
     * 角色列表（JSON）
     * 对应前端: roleList
     */
    private String roleList;
}
