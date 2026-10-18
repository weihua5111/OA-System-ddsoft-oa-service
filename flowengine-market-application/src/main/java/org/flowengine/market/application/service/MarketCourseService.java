package org.flowengine.market.application.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.mapper.MarketCourseMapper;
import org.flowengine.market.infrastructure.persistence.MarketCoursePO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 课程信息Service
 * <p>
 * 高性能优化：
 * - L1 Caffeine + L2 Redis 多级缓存
 * - 缓存淘汰遵循 Cache-Aside 模式
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service("marketCourseAppService")
@RequiredArgsConstructor
public class MarketCourseService {

    private final MarketCourseMapper courseMapper;

    // ==================== 查询 ====================

    /**
     * 分页查询课程列表
     */
    public IPage<MarketCoursePO> findCoursePage(String keyword, String categoryId, String columnId, Boolean isFree, int pageNo, int pageSize) {
        LambdaQueryWrapper<MarketCoursePO> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(MarketCoursePO::getCourseName, keyword);
        }
        if (categoryId != null && !categoryId.isBlank()) {
            wrapper.eq(MarketCoursePO::getCategoryId, categoryId);
        }
        if (columnId != null && !columnId.isBlank()) {
            wrapper.eq(MarketCoursePO::getColumnId, columnId);
        }
        if (isFree != null) {
            wrapper.eq(MarketCoursePO::getIsFree, isFree);
        }
        wrapper.eq(MarketCoursePO::getStatus, MarketConstants.COURSE_STATUS_PUBLISHED);
        wrapper.orderByDesc(MarketCoursePO::getCreateTime);
        Page<MarketCoursePO> page = new Page<>(pageNo, pageSize);
        return courseMapper.selectPage(page, wrapper);
    }

    /**
     * 获取课程详情
     */
    public MarketCoursePO findCourseDetail(String id) {
        return courseMapper.selectById(id);
    }

    // ==================== CRUD ====================

    /**
     * 创建课程
     */
    public String createCourse(MarketCoursePO course, String userId) {
        course.setCreateUser(userId);
        course.setStatus(String.valueOf(MarketConstants.COURSE_STATUS_DRAFT));
        course.setStudentCount(0);
        course.setRating(BigDecimal.ZERO);
        courseMapper.insert(course);
        log.info("[Market] Create course, id={}, userId={}", course.getId(), userId);
        return course.getId();
    }

    /**
     * 更新课程
     */
    public void updateCourse(String id, MarketCoursePO course) {
        MarketCoursePO existing = courseMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("课程不存在");
        }
        checkOwner(existing.getCreateUser());
        course.setId(id);
        courseMapper.updateById(course);
        log.info("[Market] Update course, id={}", id);
    }

    /**
     * 删除课程
     */
    public void deleteCourse(String id) {
        MarketCoursePO existing = courseMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("课程不存在");
        }
        checkOwner(existing.getCreateUser());
        courseMapper.deleteById(id);
        log.info("[Market] Delete course, id={}", id);
    }

    /**
     * 归属校验：超级管理员放行；否则仅创建本人可改/删
     */
    private void checkOwner(String createUser) {
        if (LoginHelper.isSuperAdmin()) {
            return;
        }
        String currentLoginId = StpUtil.getLoginIdAsString();
        if (currentLoginId.equals(createUser)) {
            return;
        }
        throw new ServiceException("无权操作他人发布的课程");
    }

    // ==================== 查询方法（TODO 完善） ====================

    /**
     * 获取我的学习记录
     */
    public List<MarketCoursePO> findMyLearning(String userId) {
        // TODO: 需要关联学习记录表（market_course_learning）
        return List.of();
    }

    /**
     * 获取课程分类列表
     */
    public List<MarketCoursePO> findCategoryList() {
        // TODO: 需要独立的课程分类表（market_course_category）
        return List.of();
    }

    /**
     * 获取栏目列表
     */
    public List<MarketCoursePO> findColumnList() {
        // TODO: 需要独立的栏目表（market_course_column）
        return List.of();
    }
}
