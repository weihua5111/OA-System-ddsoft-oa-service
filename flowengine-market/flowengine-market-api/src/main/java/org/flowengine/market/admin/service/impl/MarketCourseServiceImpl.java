package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.MarketCourseBo;
import org.flowengine.market.admin.domain.bo.MarketCourseChapterBo;
import org.flowengine.market.admin.domain.entity.MarketCourse;
import org.flowengine.market.admin.domain.entity.MarketCourseChapter;
import org.flowengine.market.admin.mapper.MarketCourseChapterMapper;
import org.flowengine.market.admin.mapper.MarketCourseMapper;
import org.flowengine.market.admin.service.IMarketCourseService;
import org.springframework.stereotype.Service;

/**
 * 课程 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketCourseServiceImpl implements IMarketCourseService {

    private final MarketCourseMapper courseMapper;
    private final MarketCourseChapterMapper chapterMapper;

    @Override
    public IPage<MarketCourse> queryPageList(MarketCourseBo bo) {
        LambdaQueryWrapper<MarketCourse> wrapper = new LambdaQueryWrapper<>();
        if (bo.getTitle() != null && !bo.getTitle().isBlank()) {
            wrapper.like(MarketCourse::getTitle, bo.getTitle());
        }
        if (bo.getCourseType() != null && !bo.getCourseType().isBlank()) {
            wrapper.eq(MarketCourse::getCourseType, bo.getCourseType());
        }
        if (bo.getTeacherName() != null && !bo.getTeacherName().isBlank()) {
            wrapper.like(MarketCourse::getTeacherName, bo.getTeacherName());
        }
        if (bo.getIsFree() != null) {
            wrapper.eq(MarketCourse::getIsFree, bo.getIsFree());
        }
        if (bo.getIsRecommend() != null) {
            wrapper.eq(MarketCourse::getIsRecommend, bo.getIsRecommend());
        }
        if (bo.getIsHot() != null) {
            wrapper.eq(MarketCourse::getIsHot, bo.getIsHot());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(MarketCourse::getStatus, bo.getStatus());
        }
        wrapper.orderByDesc(MarketCourse::getIsRecommend)
                .orderByDesc(MarketCourse::getIsHot)
                .orderByDesc(MarketCourse::getCreateTime);
        Page<MarketCourse> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return courseMapper.selectPage(page, wrapper);
    }

    @Override
    public MarketCourse getById(String id) {
        return courseMapper.selectById(id);
    }

    @Override
    public Boolean insert(MarketCourseBo bo) {
        MarketCourse entity = new MarketCourse();
        entity.setTitle(bo.getTitle());
        entity.setSubTitle(bo.getSubTitle());
        entity.setCoverImage(bo.getCoverImage());
        entity.setDescription(bo.getDescription());
        entity.setTeacherName(bo.getTeacherName());
        entity.setTeacherAvatar(bo.getTeacherAvatar());
        entity.setCourseType(bo.getCourseType());
        entity.setPrice(bo.getPrice());
        entity.setOriginalPrice(bo.getOriginalPrice());
        entity.setIsFree(bo.getIsFree());
        entity.setIsRecommend(bo.getIsRecommend());
        entity.setIsHot(bo.getIsHot());
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : 0);
        entity.setModuleId(bo.getModuleId());
        entity.setColumnId(bo.getColumnId());
        entity.setClassId(bo.getClassId());
        entity.setTags(bo.getTags());
        entity.setTotalDuration(0);
        entity.setTotalStudents(0);
        entity.setTotalChapters(0);
        entity.setTotalLessons(0);
        entity.setCreateBy(getUsername());
        return courseMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(MarketCourseBo bo) {
        MarketCourse entity = courseMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setTitle(bo.getTitle());
        entity.setSubTitle(bo.getSubTitle());
        entity.setCoverImage(bo.getCoverImage());
        entity.setDescription(bo.getDescription());
        entity.setTeacherName(bo.getTeacherName());
        entity.setTeacherAvatar(bo.getTeacherAvatar());
        entity.setCourseType(bo.getCourseType());
        entity.setPrice(bo.getPrice());
        entity.setOriginalPrice(bo.getOriginalPrice());
        entity.setIsFree(bo.getIsFree());
        entity.setIsRecommend(bo.getIsRecommend());
        entity.setIsHot(bo.getIsHot());
        entity.setStatus(bo.getStatus());
        entity.setModuleId(bo.getModuleId());
        entity.setColumnId(bo.getColumnId());
        entity.setClassId(bo.getClassId());
        entity.setTags(bo.getTags());
        entity.setUpdateBy(getUsername());
        return courseMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return courseMapper.deleteById(id) > 0;
    }

    @Override
    public IPage<MarketCourseChapter> queryChapterPageList(String courseId) {
        LambdaQueryWrapper<MarketCourseChapter> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketCourseChapter::getCourseId, courseId);
        wrapper.orderByAsc(MarketCourseChapter::getChapterOrder);
        Page<MarketCourseChapter> page = new Page<>(1, 100);
        return chapterMapper.selectPage(page, wrapper);
    }

    @Override
    public Boolean insertChapter(MarketCourseChapterBo bo) {
        MarketCourseChapter entity = new MarketCourseChapter();
        entity.setCourseId(bo.getCourseId());
        entity.setChapterTitle(bo.getChapterTitle());
        entity.setChapterOrder(bo.getChapterOrder());
        entity.setTotalLessons(bo.getTotalLessons());
        entity.setTotalDuration(bo.getTotalDuration());
        entity.setCreateBy(getUsername());
        boolean result = chapterMapper.insert(entity) > 0;
        if (result) {
            updateCourseStats(bo.getCourseId());
        }
        return result;
    }

    @Override
    public Boolean updateChapter(MarketCourseChapterBo bo) {
        MarketCourseChapter entity = chapterMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setChapterTitle(bo.getChapterTitle());
        entity.setChapterOrder(bo.getChapterOrder());
        entity.setTotalLessons(bo.getTotalLessons());
        entity.setTotalDuration(bo.getTotalDuration());
        entity.setUpdateBy(getUsername());
        return chapterMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteChapterById(String id) {
        MarketCourseChapter chapter = chapterMapper.selectById(id);
        if (chapter == null) {
            return false;
        }
        boolean result = chapterMapper.deleteById(id) > 0;
        if (result) {
            updateCourseStats(chapter.getCourseId());
        }
        return result;
    }

    @Override
    public Boolean study(String id) {
        courseMapper.incrementStudents(id);
        return true;
    }

    @Override
    public Boolean favorite(String id) {
        return true;
    }

    private void updateCourseStats(String courseId) {
        LambdaQueryWrapper<MarketCourseChapter> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketCourseChapter::getCourseId, courseId);
        var chapters = chapterMapper.selectList(wrapper);
        MarketCourse course = courseMapper.selectById(courseId);
        if (course != null) {
            course.setTotalChapters(chapters.size());
            int totalLessons = 0;
            int totalDuration = 0;
            for (var chapter : chapters) {
                totalLessons += chapter.getTotalLessons() != null ? chapter.getTotalLessons() : 0;
                totalDuration += chapter.getTotalDuration() != null ? chapter.getTotalDuration() : 0;
            }
            course.setTotalLessons(totalLessons);
            course.setTotalDuration(totalDuration);
            courseMapper.updateById(course);
        }
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
