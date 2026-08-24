package org.flowengine.admin.application.library.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.web.library.dto.*;
import org.flowengine.admin.web.library.vo.LibraryTreeVO;
import org.flowengine.admin.web.library.vo.LibraryVO;

import java.util.List;

/**
 * 知识库管理 服务接口
 *
 * @author 陈伟华
 */
public interface ILibraryService {

    /**
     * 创建知识库
     *
     * @param dto 创建参数
     * @return 知识库ID
     */
    Long create(LibraryCreateDTO dto);

    /**
     * 更新知识库
     *
     * @param dto 更新参数
     */
    void update(LibraryUpdateDTO dto);

    /**
     * 删除知识库
     *
     * @param id 知识库ID
     */
    void delete(Long id);

    /**
     * 获取知识库详情
     *
     * @param id 知识库ID
     * @return 知识库VO
     */
    LibraryVO getById(Long id);

    /**
     * 分页查询知识库列表
     *
     * @param dto 查询参数
     * @return 分页结果
     */
    Page<LibraryVO> queryPage(LibraryQueryDTO dto);

    /**
     * 获取知识库树形结构
     *
     * @return 树形列表
     */
    List<LibraryTreeVO> getTree();

    /**
     * 发布知识库
     *
     * @param id 知识库ID
     */
    void publish(Long id);

    /**
     * 下架知识库
     *
     * @param id 知识库ID
     */
    void unpublish(Long id);

    /**
     * 增量浏览次数
     *
     * @param id 知识库ID
     */
    void incrementViewCount(Long id);

    /**
     * 增量点赞次数
     *
     * @param id 知识库ID
     */
    void incrementLikeCount(Long id);

    /**
     * 增量收藏次数
     *
     * @param id 知识库ID
     */
    void incrementCollectCount(Long id);

    /**
     * 检查知识库编码唯一性
     *
     * @param libraryCode 知识库编码
     * @param excludeId 排除的ID
     * @return 是否唯一
     */
    boolean checkCodeUnique(String libraryCode, Long excludeId);
}
