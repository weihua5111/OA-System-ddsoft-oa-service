package org.flowengine.admin.infrastructure.recruit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.recruit.dto.RecruitPostQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.RecruitPostEntity;

import java.util.List;

/**
 * 招聘信息Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface RecruitPostMapper extends BaseMapper<RecruitPostEntity> {

    /**
     * 分页查询招聘信息
     */
    IPage<RecruitPostEntity> selectPage(Page<RecruitPostEntity> page, @Param("query") RecruitPostQueryDTO query);

    /**
     * 查询热门招聘信息
     */
    List<RecruitPostEntity> selectHotList(@Param("limit") Integer limit);

    /**
     * 根据状态查询
     */
    List<RecruitPostEntity> selectByStatus(@Param("status") String status);

    /**
     * 增加浏览次数
     */
    int incrementViewCount(@Param("id") Long id);

    /**
     * 增加投递人数
     */
    int incrementApplyNum(@Param("id") Long id);

    /**
     * 减少投递人数
     */
    int decrementApplyNum(@Param("id") Long id);
}
