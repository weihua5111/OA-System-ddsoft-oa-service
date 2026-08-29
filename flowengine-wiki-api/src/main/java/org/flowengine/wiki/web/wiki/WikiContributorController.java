package org.flowengine.wiki.web.wiki;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.wiki.application.wiki.dto.WikiContributorDTO;
import org.flowengine.wiki.application.wiki.service.WikiContributorService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 贡献榜接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/wiki/contributor")
@Tag(name = "贡献榜", description = "用户贡献统计数据接口")
public class WikiContributorController {

    private final WikiContributorService contributorService;

    @GetMapping("/list")
    @Operation(summary = "获取贡献榜", description = "获取用户贡献排行列表")
    public R<List<WikiContributorDTO>> list(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(contributorService.getContributors(pageNo, pageSize));
    }

    @GetMapping("/me")
    @Operation(summary = "获取我的贡献", description = "获取当前用户的贡献统计")
    public R<WikiContributorDTO> myContribution() {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return R.fail(401, "请先登录");
        }
        WikiContributorDTO contributor = contributorService.getUserContribution(userId);
        return R.ok(contributor);
    }

    @GetMapping("/me/rank")
    @Operation(summary = "获取我的排名", description = "获取当前用户在贡献榜的排名")
    public R<Integer> myRank() {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return R.fail(401, "请先登录");
        }
        Integer rank = contributorService.getUserRank(userId);
        return R.ok(rank != null ? rank : 0);
    }

    @GetMapping("/{userId}")
    @Operation(summary = "获取用户贡献", description = "获取指定用户的贡献统计")
    public R<WikiContributorDTO> userContribution(@PathVariable Long userId) {
        return R.ok(contributorService.getUserContribution(userId));
    }

    private Long getCurrentUserId() {
        try {
            return org.flowengine.common.satoken.utils.LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
