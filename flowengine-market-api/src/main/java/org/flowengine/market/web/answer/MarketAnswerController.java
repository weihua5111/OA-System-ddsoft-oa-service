package org.flowengine.market.web.answer;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.answer.service.MarketAnswerService;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.persistence.MarketQuestionPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 问答Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/answer/question")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketAnswerController {

    private final MarketAnswerService answerService;

    // ==================== 问题列表 ====================

    /**
     * 分页查询问题列表
     */
    @GetMapping("/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false, defaultValue = "new") String sortBy,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {

        long start = System.currentTimeMillis();
        IPage<MarketQuestionPO> page = answerService.findQuestionPage(keyword, categoryId, tag, sortBy, pageNo, pageSize);
        log.info("[Performance] QuestionList API, keyword={}, cost={}ms", keyword, System.currentTimeMillis() - start);
        return R.ok(page);
    }

    /**
     * 问题详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> detail(@PathVariable String id) {
        return R.ok(answerService.findQuestionDetail(id));
    }

    // ==================== 问题CRUD ====================

    /**
     * 发布问题
     */
    @PostMapping("/publish")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> publish(@RequestBody MarketQuestionPO question) {
        long start = System.currentTimeMillis();
        String id = answerService.publishQuestion(question, getCurrentUserId());
        log.info("[Performance] PublishQuestion API, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新问题
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> update(@PathVariable String id, @RequestBody MarketQuestionPO question) {
        answerService.updateQuestion(id, question);
        return R.ok();
    }

    /**
     * 删除问题
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> delete(@PathVariable String id) {
        answerService.deleteQuestion(id);
        return R.ok();
    }

    // ==================== 点赞/采纳 ====================

    /**
     * 点赞问题
     */
    @PostMapping("/like/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> like(@PathVariable String id) {
        answerService.likeQuestion(id);
        return R.ok();
    }

    /**
     * 采纳答案
     */
    @PostMapping("/accept")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> accept(@RequestParam String questionId, @RequestParam String answerId) {
        answerService.acceptAnswer(questionId, answerId);
        return R.ok();
    }

    // ==================== 收藏/排行榜 ====================

    /**
     * 问题分类列表
     */
    @GetMapping("/category/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> categoryList(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        return R.ok(answerService.findCategoryList(pageNo, pageSize));
    }

    /**
     * 问答排行榜
     */
    @GetMapping("/leaderboard")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> leaderboard(
            @RequestParam(required = false, defaultValue = "10") int pageSize) {
        return R.ok(answerService.findLeaderboard(pageSize));
    }

    /**
     * 我的提问
     */
    @GetMapping("/my/questions")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> myQuestions(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        return R.ok(answerService.findMyQuestions(getCurrentUserId(), pageNo, pageSize));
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
