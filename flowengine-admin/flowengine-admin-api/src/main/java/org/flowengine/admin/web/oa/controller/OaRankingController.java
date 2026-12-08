package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaRankingAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * OA排名REST API
 *
 */
@Slf4j
@RestController("feOaRankingController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/ranking")
@Tag(name = "OA排名", description = "排名相关接口")
@SaCheckLogin
public class OaRankingController {

    private final OaRankingAppService rankingAppService;

    @GetMapping("/list")
    @Operation(summary = "获取排行榜")
    public R<List<RankingItemDTO>> getList(RankingQueryDTO query) {
        log.info("获取排行榜: type={}", query.getType());
        List<RankingItemDTO> rankings = rankingAppService.getRankingList(query);
        return R.ok(rankings);
    }
}
