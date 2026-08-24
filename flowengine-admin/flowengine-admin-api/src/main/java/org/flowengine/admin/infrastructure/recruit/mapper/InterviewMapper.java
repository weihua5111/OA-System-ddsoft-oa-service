package org.flowengine.admin.infrastructure.recruit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.recruit.dto.InterviewQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.InterviewEntity;

import java.util.List;

/**
 * 面试安排Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface InterviewMapper extends BaseMapper<InterviewEntity> {

    /**
     * 分页查询面试安排
     */
    IPage<InterviewEntity> selectPage(Page<InterviewEntity> page, @Param("query") InterviewQueryDTO query);

    /**
     * 根据简历ID查询面试安排
     */
    List<InterviewEntity> selectByResumeId(@Param("resumeId") Long resumeId);

    /**
     * 根据面试官ID查询面试安排
     */
    List<InterviewEntity> selectByInterviewerId(@Param("interviewerId") Long interviewerId);

    /**
     * 查询待面试安排
     */
    List<InterviewEntity> selectPendingList();

    /**
     * 根据状态统计数量
     */
    int countByStatus(@Param("status") String status);

    /**
     * 更新面试状态
     */
    int updateStatus(@Param("id") Long id, @Param("status") String status, @Param("result") String result);
}
