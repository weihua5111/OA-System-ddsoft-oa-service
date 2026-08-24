package org.flowengine.admin.infrastructure.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.library.entity.LibraryDocumentPO;

import java.util.List;

/**
 * 知识库文档 Mapper 接口
 *
 * @author 陈伟华
 */
@Mapper
public interface LibraryDocumentMapper extends BaseMapper<LibraryDocumentPO> {

    /**
     * 根据知识库ID查询文档列表
     */
    List<LibraryDocumentPO> selectByLibraryId(@Param("libraryId") Long libraryId);

    /**
     * 根据父文档ID查询子文档列表
     */
    List<LibraryDocumentPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 根据标题模糊查询
     */
    List<LibraryDocumentPO> selectByTitleLike(@Param("title") String title);

    /**
     * 查询置顶文档
     */
    List<LibraryDocumentPO> selectTopDocuments(@Param("libraryId") Long libraryId);

    /**
     * 查询推荐文档
     */
    List<LibraryDocumentPO> selectRecommendDocuments(@Param("libraryId") Long libraryId);

    /**
     * 增量浏览次数
     */
    int incrementViewCount(@Param("id") Long id);

    /**
     * 增量点赞次数
     */
    int incrementLikeCount(@Param("id") Long id);

    /**
     * 查询已发布的文档
     */
    List<LibraryDocumentPO> selectPublishedByLibraryId(@Param("libraryId") Long libraryId);
}
