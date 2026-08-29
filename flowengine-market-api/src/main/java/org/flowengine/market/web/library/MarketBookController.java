package org.flowengine.market.web.library;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.library.service.MarketBookService;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.persistence.MarketBookPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 图书信息Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/library/book")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketBookController {

    private final MarketBookService bookService;

    // ==================== 图书列表 ====================

    /**
     * 分页查询图书列表
     */
    @GetMapping("/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false, defaultValue = "rating") String sortBy,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {

        long start = System.currentTimeMillis();
        IPage<MarketBookPO> page = bookService.findBookPage(keyword, categoryId, sortBy, pageNo, pageSize);
        log.info("[Performance] BookList API, keyword={}, cost={}ms", keyword, System.currentTimeMillis() - start);
        return R.ok(page);
    }

    /**
     * 图书详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> detail(@PathVariable String id) {
        return R.ok(bookService.findBookDetail(id));
    }

    // ==================== 图书CRUD ====================

    /**
     * 创建图书
     */
    @PostMapping("/create")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> create(@RequestBody MarketBookPO book) {
        long start = System.currentTimeMillis();
        String id = bookService.createBook(book, getCurrentUserId());
        log.info("[Performance] CreateBook API, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新图书
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> update(@PathVariable String id, @RequestBody MarketBookPO book) {
        bookService.updateBook(id, book);
        return R.ok();
    }

    /**
     * 删除图书
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> delete(@PathVariable String id) {
        bookService.deleteBook(id);
        return R.ok();
    }

    // ==================== 收藏/下载 ====================

    /**
     * 收藏图书
     */
    @PostMapping("/favorite/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> favorite(@PathVariable String id) {
        bookService.favoriteBook(id);
        return R.ok();
    }

    /**
     * 取消收藏图书
     */
    @PostMapping("/unfavorite/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> unfavorite(@PathVariable String id) {
        bookService.unfavoriteBook(id);
        return R.ok();
    }

    /**
     * 下载图书
     */
    @PostMapping("/download/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> download(@PathVariable String id) {
        bookService.downloadBook(id);
        return R.ok();
    }

    // ==================== 分类/推荐 ====================

    /**
     * 图书分类列表
     */
    @GetMapping("/category/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> categoryList() {
        return R.ok(bookService.findCategoryList());
    }

    /**
     * 热门搜索词
     */
    @GetMapping("/hot/search")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> hotSearch() {
        return R.ok(bookService.findHotSearchWords());
    }

    /**
     * 主编推荐
     */
    @GetMapping("/editor/recommend")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> editorRecommend() {
        return R.ok(bookService.findEditorRecommend());
    }

    /**
     * 图书排行榜
     */
    @GetMapping("/ranking")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> ranking(@RequestParam(required = false, defaultValue = "hot") String type) {
        return R.ok(bookService.findBookRanking(type));
    }

    // ==================== Sa-Token 用户认证 ====================

    /**
     * 获取当前登录用户ID（Sa-Token）
     */
    private String getCurrentUserId() {
        try {
            if (StpUtil.isLogin()) {
                return StpUtil.getLoginIdAsString();
            }
        } catch (Exception e) {
            log.debug("[Market] 获取当前用户ID失败: {}", e.getMessage());
        }
        return "1"; // 未登录默认返回1
    }
}
