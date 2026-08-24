package org.flowengine.appbusiness.persistence.oaproject.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.project.po.ProjectLikePO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 项目点赞Mapper
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Repository
public interface ProjectLikeMapper extends BaseMapper<ProjectLikePO> {

    /**
     * 查询项目点赞列表
     */
    List<ProjectLikePO> selectLikeListByProjectId(@Param("projectId") Long projectId);

    /**
     * 检查是否已点赞
     */
    int existsLike(@Param("projectId") Long projectId, @Param("userId") Long userId);

    /**
     * 删除点赞
     */
    int deleteLike(@Param("projectId") Long projectId, @Param("userId") Long userId);

    /**
     * 插入点赞
     */
    int insertLike(@Param("like") ProjectLikePO like);

    /**
     * 统计点赞数
     */
    int countByProjectId(@Param("projectId") Long projectId);
}
