package org.flowengine.admin.infrastructure.recruit.adapter;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.recruit.dto.InterviewQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.InterviewEntity;
import org.flowengine.admin.domain.model.recruit.repository.InterviewRepository;
import org.flowengine.admin.infrastructure.recruit.mapper.InterviewMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 面试安排仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class InterviewRepositoryAdapter implements InterviewRepository {

    private final InterviewMapper interviewMapper;

    @Override
    public Optional<InterviewEntity> findById(Long id) {
        InterviewEntity entity = interviewMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public IPage<InterviewEntity> selectPage(Page<InterviewEntity> page, InterviewQueryDTO query) {
        return interviewMapper.selectPage(page, query);
    }

    @Override
    public List<InterviewEntity> selectByResumeId(Long resumeId) {
        return interviewMapper.selectByResumeId(resumeId);
    }

    @Override
    public List<InterviewEntity> selectByInterviewerId(Long interviewerId) {
        return interviewMapper.selectByInterviewerId(interviewerId);
    }

    @Override
    public List<InterviewEntity> selectPendingList() {
        return interviewMapper.selectPendingList();
    }

    @Override
    public Long save(InterviewEntity entity) {
        interviewMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(InterviewEntity entity) {
        return interviewMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return interviewMapper.deleteById(id) > 0;
    }

    @Override
    public boolean updateStatus(Long id, String status, String result) {
        return interviewMapper.updateStatus(id, status, result) > 0;
    }
}
