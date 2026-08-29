package org.flowengine.market.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.service.MarketCourseService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.persistence.MarketCoursePO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 课程信息Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/college/course")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketCourseFrontendController {

    private final MarketCourseService courseService;

    // ==================== 课程列表 ====================

    /**
     * 分页查询课程列表
     */
    @GetMapping("/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String columnId,
            @RequestParam(required = false) Boolean isFree,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {

        long start = System.currentTimeMillis();
        IPage<MarketCoursePO> page = courseService.findCoursePage(keyword, categoryId, columnId, isFree, pageNo, pageSize);
        log.info("[Performance] CourseList API, keyword={}, cost={}ms", keyword, System.currentTimeMillis() - start);
        return R.ok(page);
    }

    /**
     * 课程详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> detail(@PathVariable String id) {
        return R.ok(courseService.findCourseDetail(id));
    }

    // ==================== 课程CRUD ====================

    /**
     * 创建课程
     */
    @PostMapping("/create")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> create(@RequestBody MarketCoursePO course) {
        long start = System.currentTimeMillis();
        String id = courseService.createCourse(course, getCurrentUserId());
        log.info("[Performance] CreateCourse API, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新课程
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> update(@PathVariable String id, @RequestBody MarketCoursePO course) {
        courseService.updateCourse(id, course);
        return R.ok();
    }

    /**
     * 删除课程
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> delete(@PathVariable String id) {
        courseService.deleteCourse(id);
        return R.ok();
    }

    // ==================== 学习 ====================

    /**
     * 开始学习
     */
    @PostMapping("/learn/start")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> startLearn(
            @RequestParam String courseId,
            @RequestParam String chapterId) {
        // TODO: 实现开始学习逻辑
        return R.ok();
    }

    /**
     * 更新学习进度
     */
    @PostMapping("/learn/progress")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> updateProgress(
            @RequestParam String chapterId,
            @RequestParam int progress) {
        // TODO: 实现更新学习进度逻辑
        return R.ok();
    }

    /**
     * 我的学习记录
     */
    @GetMapping("/learn/my")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> myLearning() {
        return R.ok(courseService.findMyLearning(getCurrentUserId()));
    }

    // ==================== 分类/栏目 ====================

    /**
     * 课程分类列表
     */
    @GetMapping("/category/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> categoryList() {
        return R.ok(courseService.findCategoryList());
    }

    /**
     * 栏目列表
     */
    @GetMapping("/column/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> columnList() {
        return R.ok(courseService.findColumnList());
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
