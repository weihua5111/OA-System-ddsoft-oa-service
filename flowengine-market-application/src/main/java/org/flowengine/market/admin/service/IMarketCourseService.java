package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.MarketCourseBo;
import org.flowengine.market.admin.domain.bo.MarketCourseChapterBo;
import org.flowengine.market.admin.domain.entity.MarketCourse;
import org.flowengine.market.admin.domain.entity.MarketCourseChapter;

/**
 * 课程 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IMarketCourseService {

    /**
     * 分页查询课程列表
     */
    IPage<MarketCourse> queryPageList(MarketCourseBo bo);

    /**
     * 获取课程详情
     */
    MarketCourse getById(String id);

    /**
     * 新增课程
     */
    Boolean insert(MarketCourseBo bo);

    /**
     * 修改课程
     */
    Boolean update(MarketCourseBo bo);

    /**
     * 删除课程
     */
    Boolean deleteById(String id);

    /**
     * 分页查询章节列表
     */
    IPage<MarketCourseChapter> queryChapterPageList(String courseId);

    /**
     * 添加章节
     */
    Boolean insertChapter(MarketCourseChapterBo bo);

    /**
     * 修改章节
     */
    Boolean updateChapter(MarketCourseChapterBo bo);

    /**
     * 删除章节
     */
    Boolean deleteChapterById(String id);

    /**
     * 开始学习
     */
    Boolean study(String id);

    /**
     * 收藏课程
     */
    Boolean favorite(String id);
}
