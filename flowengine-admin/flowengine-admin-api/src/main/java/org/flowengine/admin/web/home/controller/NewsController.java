package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.NewsDTO;
import org.flowengine.admin.application.home.dto.NoticeDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 新闻公告REST API
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/news")
@Tag(name = "新闻公告", description = "新闻公告相关接口")
public class NewsController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取新闻列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取新闻列表", description = "获取新闻列表")
    public R<List<NewsDTO>> getNewsList() {
        log.info("获取新闻列表");
        List<NewsDTO> news = homeDashboardAppService.getNewsList();
        return R.ok(news);
    }

    /**
     * 获取新闻详情
     */
    @GetMapping("/detail/{id}")
    @Operation(summary = "获取新闻详情", description = "根据ID获取新闻详情")
    public R<NewsDTO> getNewsDetail(
            @Parameter(description = "新闻ID") @PathVariable Long id) {
        log.info("获取新闻详情: newsId={}", id);
        NewsDTO news = homeDashboardAppService.getNewsDetail(id);
        return R.ok(news);
    }
}
