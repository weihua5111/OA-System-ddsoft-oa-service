package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.dto.InfoArticleLogVO;
import org.flowengine.community.application.info.dto.InfoArticleQueryDTO;
import org.flowengine.community.application.info.dto.InfoArticleReadVO;
import org.flowengine.community.application.info.dto.InfoArticleSaveDTO;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 信息文章接口（门户浏览 + 作者发布/编辑/删除/分享）
 * <p>
 * 门户列表、详情无需登录（可见范围在 Service 层用当前用户ID过滤）；
 * 发布/编辑/删除/分享需要登录态（LoginHelper 获取当前用户）。
 *
 */
@RestController
@RequestMapping("/fe/info-c/article")
@SaCheckLogin
public class InfoArticleController {

    private final InfoArticleService articleService;

    public InfoArticleController(InfoArticleService articleService) {
        this.articleService = articleService;
    }

    /**
     * 文章分页列表（门户浏览口径）
     * <p>queryType 不作为授权依据：Service 会按当前用户重新判定，非管理员传 manage/all 一律降回门户口径。</p>
     */
    @GetMapping("/page")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> page(InfoArticleQueryDTO query) {
        return R.ok(articleService.page(query, LoginHelper.getUserIdStr()));
    }

    /**
     * 我的文章（作者维度分页）
     */
    @GetMapping("/my")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> my(@RequestParam(required = false) String keyword,
                   @RequestParam(defaultValue = "1") int pageNo,
                   @RequestParam(defaultValue = "20") int pageSize) {
        InfoArticleQueryDTO query = new InfoArticleQueryDTO();
        query.setKeyword(keyword);
        query.setUserId(LoginHelper.getUserIdStr());
        query.setQueryType("all");
        query.setPageNo(pageNo);
        query.setPageSize(pageSize);
        return R.ok(articleService.page(query, LoginHelper.getUserIdStr()));
    }

    /**
     * 文章详情（含当前用户点赞/收藏状态）
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> detail(@PathVariable Long id) {
        return R.ok(articleService.detail(id, LoginHelper.getUserIdStr()));
    }

    /**
     * 发布文章
     */
    @PostMapping("/publish")
    @RateLimiter(name = "communityArticleCreateLimiter")
    public R<Long> publish(@Valid @RequestBody InfoArticleSaveDTO dto) {
        // 头像地址当前不强制，待接入统一附件上传后由前端补充
        return R.ok(articleService.publish(dto, LoginHelper.getUserIdStr(),
            LoginHelper.getNickName(), null));
    }

    /**
     * 编辑文章（作者本人）
     */
    @PostMapping("/update")
    @RateLimiter(name = "communityArticleCreateLimiter")
    public R<Void> update(@Valid @RequestBody InfoArticleSaveDTO dto) {
        articleService.update(dto, LoginHelper.getUserIdStr(), LoginHelper.getNickName());
        return R.ok();
    }

    /**
     * 删除文章（作者本人）
     */
    @PostMapping("/delete/{id}")
    public R<Void> delete(@PathVariable Long id) {
        articleService.delete(id, LoginHelper.getUserIdStr(), LoginHelper.getNickName());
        return R.ok();
    }

    /**
     * 分享计数+1
     */
    @PostMapping("/share/{id}")
    public R<Void> share(@PathVariable Long id) {
        articleService.share(id);
        return R.ok();
    }

    /**
     * 文章操作日志（新建/编辑/审核/删除逐条留痕，按操作时间倒序）
     * <p>可见性：作者本人或内容管理员（日志里含审核意见），判定在 Service 层。</p>
     */
    @GetMapping("/logs/{id}")
    public R<List<InfoArticleLogVO>> logs(@PathVariable Long id) {
        return R.ok(articleService.listLogs(id, LoginHelper.getUserIdStr()));
    }

    /**
     * 文章阅读明细（逐人阅读记录，按阅读时间倒序）
     * <p>可见性：作者本人或内容管理员（属他人行为数据），判定在 Service 层。</p>
     */
    @GetMapping("/reads/{id}")
    public R<List<InfoArticleReadVO>> reads(@PathVariable Long id) {
        return R.ok(articleService.listReads(id, LoginHelper.getUserIdStr()));
    }
}