package org.flowengine.admin.application.library.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.web.library.dto.ChapterCreateDTO;
import org.flowengine.admin.web.library.dto.ChapterQueryDTO;
import org.flowengine.admin.web.library.dto.ChapterUpdateDTO;
import org.flowengine.admin.web.library.dto.EbookCreateDTO;
import org.flowengine.admin.web.library.dto.EbookQueryDTO;
import org.flowengine.admin.web.library.dto.EbookUpdateDTO;
import org.flowengine.admin.web.library.dto.ScoreDTO;
import org.flowengine.admin.web.library.vo.EbookChapterVO;
import org.flowengine.admin.web.library.vo.EbookVO;

import java.util.List;

/**
 * 电子书管理 服务接口
 *
 * @author 陈伟华
 */
public interface IEbookService {

    /**
     * 创建电子书
     *
     * @param dto 创建参数
     * @return 电子书ID
     */
    Long create(EbookCreateDTO dto);

    /**
     * 更新电子书
     *
     * @param dto 更新参数
     */
    void update(EbookUpdateDTO dto);

    /**
     * 删除电子书
     *
     * @param id 电子书ID
     */
    void delete(Long id);

    /**
     * 获取电子书详情
     *
     * @param id 电子书ID
     * @return 电子书VO
     */
    EbookVO getById(Long id);

    /**
     * 分页查询电子书列表
     *
     * @param dto 查询参数
     * @return 分页结果
     */
    Page<EbookVO> queryPage(EbookQueryDTO dto);

    /**
     * 发布电子书
     *
     * @param id 电子书ID
     */
    void publish(Long id);

    /**
     * 下架电子书
     *
     * @param id 电子书ID
     */
    void unpublish(Long id);

    /**
     * 阅读电子书
     *
     * @param id 电子书ID
     * @return 电子书VO（含章节）
     */
    EbookVO read(Long id);

    /**
     * 添加章节
     *
     * @param ebookId 电子书ID
     * @param dto 章节参数
     * @return 章节ID
     */
    Long addChapter(Long ebookId, ChapterCreateDTO dto);

    /**
     * 更新章节
     *
     * @param dto 更新参数
     */
    void updateChapter(ChapterUpdateDTO dto);

    /**
     * 删除章节
     *
     * @param id 章节ID
     */
    void deleteChapter(Long id);

    /**
     * 获取章节列表
     *
     * @param ebookId 电子书ID
     * @return 章节列表
     */
    List<EbookChapterVO> getChapters(Long ebookId);

    /**
     * 获取章节详情
     *
     * @param id 章节ID
     * @return 章节VO
     */
    EbookChapterVO getChapterById(Long id);

    /**
     * 评分
     *
     * @param id 电子书ID
     * @param scoreDTO 评分参数
     */
    void score(Long id, ScoreDTO scoreDTO);

    /**
     * 增量浏览次数
     *
     * @param id 电子书ID
     */
    void incrementViewCount(Long id);

    /**
     * 增量阅读次数
     *
     * @param id 电子书ID
     */
    void incrementReadCount(Long id);

    /**
     * 增量下载次数
     *
     * @param id 电子书ID
     */
    void incrementDownloadCount(Long id);

    /**
     * 检查电子书编码唯一性
     *
     * @param ebookCode 电子书编码
     * @param excludeId 排除的ID
     * @return 是否唯一
     */
    boolean checkCodeUnique(String ebookCode, Long excludeId);
}
