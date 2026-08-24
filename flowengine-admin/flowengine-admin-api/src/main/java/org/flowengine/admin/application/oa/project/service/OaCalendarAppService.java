package org.flowengine.admin.application.oa.project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * OA日历应用服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaCalendarAppService {

    public List<CalendarEventDTO> getEvents(Integer year, Integer month, String projectId) {
        log.info("获取日历事件列表: year={}, month={}, projectId={}", year, month, projectId);
        return new ArrayList<>();
    }
}
