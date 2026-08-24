package org.flowengine.admin.infrastructure.recruit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.recruit.dto.ResumeQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.ResumeEntity;

import java.util.List;
import java.util.Map;

/**
 * 简历Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface ResumeMapper extends BaseMapper<ResumeEntity> {

    /**
     * 分页查询简历
     */
    IPage<ResumeEntity> selectPage(Page<ResumeEntity> page, @Param("query") ResumeQueryDTO query);

    /**
     * 查询我的投递记录
     */
    IPage<ResumeEntity> selectMyPage(Page<ResumeEntity> page, @Param("userId") Long userId, @Param("query") ResumeQueryDTO query);

    /**
     * 根据岗位ID查询简历
     */
    List<ResumeEntity> selectByPostId(@Param("postId") Long postId);

    /**
     * 根据用户ID查询简历
     */
    List<ResumeEntity> selectByUserId(@Param("userId") Long userId);

    /**
     * 统计简历数量
     */
    Map<String, Object> countStatistics();

    /**
     * 统计今日投递数
     */
    int countTodayApply();

    /**
     * 根据状态统计数量
     */
    int countByStatus(@Param("status") String status);
}
