package org.flowengine.admin.application.recruit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.recruit.dto.InterviewQueryDTO;
import org.flowengine.admin.application.recruit.dto.InterviewSaveDTO;
import org.flowengine.admin.domain.model.recruit.entity.InterviewEntity;

import java.util.List;

/**
 * 面试安排服务接口
 *
 * @author 陈伟华
 */
public interface InterviewService {

    /**
     * 分页查询面试安排
     */
    IPage<InterviewEntity> page(InterviewQueryDTO query);

    /**
     * 根据ID查询
     */
    InterviewEntity getById(Long id);

    /**
     * 新增面试安排
     */
    InterviewEntity create(InterviewSaveDTO dto);

    /**
     * 更新面试安排
     */
    InterviewEntity update(InterviewSaveDTO dto);

    /**
     * 删除面试安排
     */
    boolean delete(Long id);

    /**
     * 根据简历ID查询面试安排
     */
    List<InterviewEntity> getByResumeId(Long resumeId);

    /**
     * 根据面试官ID查询面试安排
     */
    List<InterviewEntity> getByInterviewerId(Long interviewerId);

    /**
     * 查询待面试安排
     */
    List<InterviewEntity> getPendingList();

    /**
     * 更新面试结果
     */
    boolean updateResult(Long id, String status, String result);
}
