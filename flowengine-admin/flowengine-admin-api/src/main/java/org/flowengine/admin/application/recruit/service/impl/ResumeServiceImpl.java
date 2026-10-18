package org.flowengine.admin.application.recruit.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.recruit.dto.ResumeAuditDTO;
import org.flowengine.admin.application.recruit.dto.ResumeQueryDTO;
import org.flowengine.admin.application.recruit.dto.ResumeSaveDTO;
import org.flowengine.admin.application.recruit.service.ResumeService;
import org.flowengine.admin.domain.model.recruit.entity.ResumeEntity;
import org.flowengine.admin.domain.model.recruit.repository.RecruitPostRepository;
import org.flowengine.admin.domain.model.recruit.repository.ResumeRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 简历服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeServiceImpl implements ResumeService {

    private final ResumeRepository resumeRepository;
    private final RecruitPostRepository recruitPostRepository;

    @Override
    public IPage<ResumeEntity> page(ResumeQueryDTO query) {
        Page<ResumeEntity> page = new Page<>(query.getPageNum(), query.getPageSize());
        return resumeRepository.selectPage(page, query);
    }

    @Override
    public IPage<ResumeEntity> getMyPage(ResumeQueryDTO query) {
        Long userId = LoginHelper.getUserId();
        Page<ResumeEntity> page = new Page<>(query.getPageNum(), query.getPageSize());
        return resumeRepository.selectMyPage(page, userId, query);
    }

    @Override
    public ResumeEntity getById(Long id) {
        return resumeRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResumeEntity create(ResumeSaveDTO dto) {
        Long userId = LoginHelper.getUserId();

        ResumeEntity entity = new ResumeEntity();
        copyProperties(dto, entity);
        entity.setUserId(userId);
        entity.setApplyTime(LocalDateTime.now());
        entity.setAuditStatus(dto.getAuditStatus() != null ? dto.getAuditStatus() : ResumeEntity.AUDIT_STATUS_PENDING);
        entity.setCreateTime(LocalDateTime.now());

        resumeRepository.save(entity);

        // 更新岗位投递人数
        if (entity.getTargetPostId() != null) {
            recruitPostRepository.incrementApplyNum(entity.getTargetPostId());
        }

        log.info("新增简历成功: id={}, name={}", entity.getId(), entity.getName());
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResumeEntity update(ResumeSaveDTO dto) {
        ResumeEntity entity = resumeRepository.findById(dto.getId())
                .orElseThrow(() -> new IllegalArgumentException("简历不存在"));

        // 20261017-安全整改（F-08）：仅本人或持 recruit:resume:edit 权限者可修改
        if (!LoginHelper.getUserId().equals(entity.getUserId())
                && !StpUtil.hasPermission("recruit:resume:edit")) {
            throw new ServiceException("只能修改本人投递的简历");
        }

        // 如果变更了目标岗位，需要更新投递人数
        Long oldPostId = entity.getTargetPostId();
        Long newPostId = dto.getTargetPostId();

        copyProperties(dto, entity);
        entity.setUpdateTime(LocalDateTime.now());

        resumeRepository.updateById(entity);

        // 更新岗位投递人数
        if (newPostId != null && !newPostId.equals(oldPostId)) {
            if (oldPostId != null) {
                recruitPostRepository.decrementApplyNum(oldPostId);
            }
            recruitPostRepository.incrementApplyNum(newPostId);
        }

        log.info("更新简历成功: id={}, name={}", entity.getId(), entity.getName());
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        ResumeEntity entity = resumeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("简历不存在"));

        // 20261017-安全整改（F-08）：仅本人或持 recruit:resume:remove 权限者可删除
        if (!LoginHelper.getUserId().equals(entity.getUserId())
                && !StpUtil.hasPermission("recruit:resume:remove")) {
            throw new ServiceException("只能删除本人投递的简历");
        }

        // 更新岗位投递人数
        if (entity.getTargetPostId() != null) {
            recruitPostRepository.decrementApplyNum(entity.getTargetPostId());
        }

        boolean result = resumeRepository.deleteById(id);
        log.info("删除简历成功: id={}", id);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean audit(Long id, ResumeAuditDTO dto) {
        ResumeEntity entity = resumeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("简历不存在"));

        entity.setAuditStatus(dto.getAuditStatus());
        entity.setAuditOpinion(dto.getAuditOpinion());
        entity.setUpdateTime(LocalDateTime.now());

        boolean result = resumeRepository.updateById(entity);
        log.info("审核简历成功: id={}, auditStatus={}", id, dto.getAuditStatus());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancel(Long id) {
        ResumeEntity entity = resumeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("简历不存在"));

        Long userId = LoginHelper.getUserId();
        if (!userId.equals(entity.getUserId())) {
            throw new IllegalArgumentException("只能取消自己的投递记录");
        }

        // 更新岗位投递人数
        if (entity.getTargetPostId() != null) {
            recruitPostRepository.decrementApplyNum(entity.getTargetPostId());
        }

        boolean result = resumeRepository.deleteById(id);
        log.info("取消投递成功: id={}", id);
        return result;
    }

    @Override
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = resumeRepository.countStatistics();
        if (stats == null) {
            stats = new HashMap<>();
        }

        int total = stats.get("total") != null ? ((Number) stats.get("total")).intValue() : 0;
        int pending = resumeRepository.countByStatus(ResumeEntity.AUDIT_STATUS_PENDING);
        int passed = resumeRepository.countByStatus(ResumeEntity.AUDIT_STATUS_PASSED);
        int rejected = resumeRepository.countByStatus(ResumeEntity.AUDIT_STATUS_REJECTED);
        int todayApply = resumeRepository.countTodayApply();

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("pending", pending);
        result.put("passed", passed);
        result.put("rejected", rejected);
        result.put("todayApply", todayApply);

        return result;
    }

    @Override
    public List<ResumeEntity> getByPostId(Long postId) {
        return resumeRepository.selectByPostId(postId);
    }

    @Override
    public List<ResumeEntity> getByUserId(Long userId) {
        return resumeRepository.selectByUserId(userId);
    }

    private void copyProperties(ResumeSaveDTO dto, ResumeEntity entity) {
        entity.setName(dto.getName());
        entity.setSex(dto.getSex());
        entity.setAge(dto.getAge());
        entity.setPhone(dto.getPhone());
        entity.setEmail(dto.getEmail());
        entity.setEducation(dto.getEducation());
        entity.setSchool(dto.getSchool());
        entity.setMajor(dto.getMajor());
        entity.setWorkYears(dto.getWorkYears());
        entity.setCurrentCompany(dto.getCurrentCompany());
        entity.setCurrentPosition(dto.getCurrentPosition());
        entity.setExpectedSalaryMin(dto.getExpectedSalaryMin());
        entity.setExpectedSalaryMax(dto.getExpectedSalaryMax());
        entity.setExpectedPosition(dto.getExpectedPosition());
        entity.setExpectedLocation(dto.getExpectedLocation());
        entity.setResumeFile(dto.getResumeFile());
        entity.setResumeFileName(dto.getResumeFileName());
        entity.setTargetPostId(dto.getTargetPostId());
        entity.setTargetPostName(dto.getTargetPostName());
        entity.setSelfEvaluation(dto.getSelfEvaluation());
        entity.setWorkExperience(dto.getWorkExperience());
        entity.setProjectExperience(dto.getProjectExperience());
        entity.setRemark(dto.getRemark());
    }
}
