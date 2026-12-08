package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.TopicDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 专题REST API
 * 提供首页专题列表
 *
 */
@Slf4j
@RestController("feTopicController")
@RequiredArgsConstructor
@RequestMapping("/fe/topic")
@Tag(name = "专题", description = "专题接口")
@SaCheckLogin
public class TopicController {

    private final HomeDashboardAppService dashboardAppService;

    /**
     * 获取专题列表
     * 对应 AffairsTopicPanel 组件
     *
     * @return 专题列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取专题列表", description = "获取首页专题列表，包含子项")
    public R<List<TopicDTO>> getTopicList() {
        log.info("获取专题列表");
        List<TopicDTO> topics = dashboardAppService.getTopicList();
        return R.ok(topics);
    }
}
