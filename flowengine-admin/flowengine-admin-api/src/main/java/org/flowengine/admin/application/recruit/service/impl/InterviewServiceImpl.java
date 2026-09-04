package org.flowengine.admin.application.recruit.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.recruit.dto.InterviewQueryDTO;
import org.flowengine.admin.application.recruit.dto.InterviewSaveDTO;
import org.flowengine.admin.application.recruit.service.InterviewService;
import org.flowengine.admin.domain.model.recruit.entity.InterviewEntity;
import org.flowengine.admin.domain.model.recruit.entity.ResumeEntity;
import org.flowengine.admin.domain.model.recruit.repository.InterviewRepository;
import org.flowengine.admin.domain.model.recruit.repository.ResumeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 面试安排服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewServiceImpl implements InterviewService {

    private final InterviewRepository interviewRepository;
    private final ResumeRepository resumeRepository;

    @Override
    public IPage<InterviewEntity> page(InterviewQueryDTO query) {
        Page<InterviewEntity> page = new Page<>(query.getPageNum(), query.getPageSize());
        return interviewRepository.selectPage(page, query);
    }

    @Override
    public InterviewEntity getById(Long id) {
        return interviewRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InterviewEntity create(InterviewSaveDTO dto) {
        InterviewEntity entity = new InterviewEntity();
        copyProperties(dto, entity);
        entity.setStatus(dto.getStatus() != null ? dto.getStatus() : InterviewEntity.STATUS_PENDING);
        entity.setCreateTime(LocalDateTime.now());

        interviewRepository.save(entity);

        // 更新简历面试时间
        if (dto.getResumeId() != null) {
            ResumeEntity resume = resumeRepository.findById(dto.getResumeId()).orElse(null);
            if (resume != null) {
                resume.setInterviewTime(dto.getInterviewTime());
                resumeRepository.updateById(resume);
            }
        }

        log.info("新增面试安排成功: id={}, candidateName={}", entity.getId(), entity.getCandidateName());
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InterviewEntity update(InterviewSaveDTO dto) {
        InterviewEntity entity = interviewRepository.findById(dto.getId())
                .orElseThrow(() -> new IllegalArgumentException("面试安排不存在"));

        copyProperties(dto, entity);
        entity.setUpdateTime(LocalDateTime.now());

        interviewRepository.updateById(entity);

        // 更新简历面试时间
        if (dto.getResumeId() != null) {
            ResumeEntity resume = resumeRepository.findById(dto.getResumeId()).orElse(null);
            if (resume != null) {
                resume.setInterviewTime(dto.getInterviewTime());
                resumeRepository.updateById(resume);
            }
        }

        log.info("更新面试安排成功: id={}, candidateName={}", entity.getId(), entity.getCandidateName());
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        InterviewEntity entity = interviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("面试安排不存在"));

        boolean result = interviewRepository.deleteById(id);
        log.info("删除面试安排成功: id={}", id);
        return result;
    }

    @Override
    public List<InterviewEntity> getByResumeId(Long resumeId) {
        return interviewRepository.selectByResumeId(resumeId);
    }

    @Override
    public List<InterviewEntity> getByInterviewerId(Long interviewerId) {
        return interviewRepository.selectByInterviewerId(interviewerId);
    }

    @Override
    public List<InterviewEntity> getPendingList() {
        return interviewRepository.selectPendingList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateResult(Long id, String status, String result) {
        InterviewEntity entity = interviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("面试安排不存在"));

        boolean updateCount = interviewRepository.updateStatus(id, status, result);
        log.info("更新面试结果成功: id={}, status={}, result={}", id, status, result);
        return updateCount;
    }

    private void copyProperties(InterviewSaveDTO dto, InterviewEntity entity) {
        entity.setResumeId(dto.getResumeId());
        entity.setCandidateName(dto.getCandidateName());
        entity.setCandidatePhone(dto.getCandidatePhone());
        entity.setTargetPosition(dto.getTargetPosition());
        entity.setInterviewTime(dto.getInterviewTime());
        entity.setInterviewLocation(dto.getInterviewLocation());
        entity.setInterviewerId(dto.getInterviewerId());
        entity.setInterviewerName(dto.getInterviewerName());
        entity.setInterviewerContact(dto.getInterviewerContact());
        entity.setInterviewType(dto.getInterviewType());
        if (dto.getStatus() != null) {
            entity.setStatus(dto.getStatus());
        }
        entity.setResult(dto.getResult());
        entity.setRemark(dto.getRemark());
        entity.setPostId(dto.getPostId());
    }
}
