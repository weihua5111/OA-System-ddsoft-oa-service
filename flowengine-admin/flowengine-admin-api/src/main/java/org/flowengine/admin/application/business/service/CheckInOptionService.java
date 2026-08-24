package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.business.dto.CheckInOptionDTO;

/**
 * 考勤选项配置服务接口
 * 前后端对齐 - 适配前端 clock-setting.vue 组件的 CheckInOption 类型
 *
 * @author 陈伟华
 */
public interface CheckInOptionService {

    /**
     * 获取考勤配置选项
     * 整合所有考勤相关配置为一个完整对象
     */
    CheckInOptionDTO getCheckInOption();

    /**
     * 保存考勤配置选项
     */
    boolean saveCheckInOption(CheckInOptionDTO option);
}
