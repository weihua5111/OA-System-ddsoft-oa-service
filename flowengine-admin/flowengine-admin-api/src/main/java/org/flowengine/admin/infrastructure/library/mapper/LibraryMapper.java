package org.flowengine.admin.infrastructure.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.library.entity.LibraryPO;

import java.util.List;

/**
 * 知识库 Mapper 接口
 *
 * @author 陈伟华
 */
@Mapper
public interface LibraryMapper extends BaseMapper<LibraryPO> {

    /**
     * 根据状态查询知识库列表
     */
    List<LibraryPO> selectByStatus(@Param("status") String status);

    /**
     * 根据分类查询知识库列表
     */
    List<LibraryPO> selectByCategory(@Param("category") String category);

    /**
     * 查询已发布的知识库列表
     */
    List<LibraryPO> selectPublishedList();

    /**
     * 增量浏览次数
     */
    int incrementViewCount(@Param("id") Long id);

    /**
     * 增量点赞次数
     */
    int incrementLikeCount(@Param("id") Long id);

    /**
     * 增量收藏次数
     */
    int incrementCollectCount(@Param("id") Long id);
}
