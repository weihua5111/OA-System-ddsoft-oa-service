package org.flowengine.admin.application.business.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 考勤配置DTO
 * 前后端对齐 - 适配前端 clock-setting.vue 组件的 CheckInOption 类型
 *
 * @author FlowEngine对齐开发
 */
@Data
@Accessors(chain = true)
public class CheckInOptionDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 位置考勤列表
     * 对应前端: locList
     */
    private List<CheckInLocationDTO> locList;

    /**
     * PC考勤人员列表
     * 对应前端: pcUserList
     */
    private List<UserRefDTO> pcUserList;

    /**
     * 打卡按钮限制选项
     * 对应前端: checkInGroupOption { flag }
     */
    private CheckInGroupOptionDTO checkInGroupOption;

    /**
     * 打卡人员时间组列表
     * 对应前端: setList
     */
    private List<CheckInUserItemDTO> setList;

    /**
     * 自由打卡人员列表（不受限制人员）
     * 对应前端: freeUserList
     */
    private List<UserRefDTO> freeUserList;

    /**
     * 打卡提醒配置
     * 对应前端: checkInRemind
     */
    private CheckInRemindDTO checkInRemind;

    /**
     * 考勤匹配配置（月报）
     * 对应前端: checkInMatch
     */
    private CheckInMatchDTO checkInMatch;

    /**
     * 地址列表（月报）
     * 对应前端: addrList
     */
    private List<CheckInAddrDTO> addrList;
}
