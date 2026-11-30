package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.dto.CheckInAddrDTO;
import org.flowengine.admin.application.business.dto.CheckInGroupOptionDTO;
import org.flowengine.admin.application.business.dto.CheckInLocationDTO;
import org.flowengine.admin.application.business.dto.CheckInMatchDTO;
import org.flowengine.admin.application.business.dto.CheckInOptionDTO;
import org.flowengine.admin.application.business.dto.CheckInRemindDTO;
import org.flowengine.admin.application.business.dto.CheckInUserItemDTO;
import org.flowengine.admin.application.business.dto.UserRefDTO;
import org.flowengine.admin.application.business.service.CheckInOptionService;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 考勤选项配置服务实现类
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckInOptionServiceImpl implements CheckInOptionService {

    @Override
    public CheckInOptionDTO getCheckInOption() {
        CheckInOptionDTO option = new CheckInOptionDTO();
        
        // 初始化位置考勤列表
        option.setLocList(new ArrayList<>());
        
        // 初始化PC考勤人员列表
        option.setPcUserList(new ArrayList<>());
        
        // 初始化打卡按钮限制选项
        CheckInGroupOptionDTO groupOption = new CheckInGroupOptionDTO();
        groupOption.setFlag(false);
        option.setCheckInGroupOption(groupOption);
        
        // 初始化打卡人员时间组列表
        option.setSetList(new ArrayList<>());
        
        // 初始化自由打卡人员列表
        option.setFreeUserList(new ArrayList<>());
        
        // 初始化打卡提醒配置
        CheckInRemindDTO remind = new CheckInRemindDTO();
        remind.setEnabled(false);
        remind.setAdvanceMinutes(30);
        option.setCheckInRemind(remind);
        
        // 初始化考勤匹配配置
        option.setCheckInMatch(new CheckInMatchDTO());
        
        // 初始化地址列表
        option.setAddrList(new ArrayList<>());
        
        return option;
    }

    @Override
    public boolean saveCheckInOption(CheckInOptionDTO option) {
        // 考勤打卡配置保存暂未支持：当前不存在 check_in_option 数据表/实体/仓储，
        // 无法持久化。显式抛出异常而非假成功，避免前端误以为配置已保存。
        log.warn("[考勤设置] 保存考勤配置未支持（缺少数据表基础设施）, option={}", option);
        throw new ServiceException("考勤打卡配置保存功能尚未实现（缺少数据表支持），请等待后续版本");
    }
}
