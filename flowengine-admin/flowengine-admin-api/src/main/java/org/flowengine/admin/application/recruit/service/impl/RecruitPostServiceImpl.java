package org.flowengine.admin.application.recruit.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.recruit.dto.RecruitPostQueryDTO;
import org.flowengine.admin.application.recruit.dto.RecruitPostSaveDTO;
import org.flowengine.admin.application.recruit.service.RecruitPostService;
import org.flowengine.admin.domain.model.recruit.entity.RecruitPostEntity;
import org.flowengine.admin.domain.model.recruit.repository.RecruitPostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 招聘信息服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecruitPostServiceImpl implements RecruitPostService {

    private final RecruitPostRepository recruitPostRepository;

    @Override
    public IPage<RecruitPostEntity> page(RecruitPostQueryDTO query) {
        Page<RecruitPostEntity> page = new Page<>(query.getPageNum(), query.getPageSize());
        return recruitPostRepository.selectPage(page, query);
    }

    @Override
    public List<RecruitPostEntity> getHotList(Integer limit) {
        return recruitPostRepository.selectHotList(limit != null ? limit : 10);
    }

    @Override
    public IPage<RecruitPostEntity> getPublicPage(RecruitPostQueryDTO query) {
        query.setStatus(RecruitPostEntity.STATUS_RECRUITING);
        Page<RecruitPostEntity> page = new Page<>(query.getPageNum(), query.getPageSize());
        return recruitPostRepository.selectPage(page, query);
    }

    @Override
    public RecruitPostEntity getById(Long id) {
        return recruitPostRepository.findById(id).orElse(null);
    }

    @Override
    public RecruitPostEntity getPublicById(Long id) {
        RecruitPostEntity post = recruitPostRepository.findById(id).orElse(null);
        if (post != null && RecruitPostEntity.STATUS_RECRUITING.equals(post.getStatus())) {
            recruitPostRepository.incrementViewCount(id);
            post.setViewCount(post.getViewCount() != null ? post.getViewCount() + 1 : 1);
        }
        return post;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RecruitPostEntity create(RecruitPostSaveDTO dto) {
        RecruitPostEntity entity = new RecruitPostEntity();
        copyProperties(dto, entity);
        entity.setApplyNum(0);
        entity.setViewCount(0);
        entity.setStatus(dto.getStatus() != null ? dto.getStatus() : RecruitPostEntity.STATUS_RECRUITING);
        entity.setIsTop(dto.getIsTop() != null ? dto.getIsTop() : RecruitPostEntity.IS_TOP_NO);
        entity.setCreateTime(LocalDateTime.now());

        recruitPostRepository.save(entity);
        log.info("新增招聘信息成功: id={}, postName={}", entity.getId(), entity.getPostName());
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RecruitPostEntity update(RecruitPostSaveDTO dto) {
        RecruitPostEntity entity = recruitPostRepository.findById(dto.getId())
                .orElseThrow(() -> new IllegalArgumentException("招聘信息不存在"));

        copyProperties(dto, entity);
        entity.setUpdateTime(LocalDateTime.now());

        recruitPostRepository.updateById(entity);
        log.info("更新招聘信息成功: id={}, postName={}", entity.getId(), entity.getPostName());
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        RecruitPostEntity entity = recruitPostRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("招聘信息不存在"));

        boolean result = recruitPostRepository.deleteById(id);
        log.info("删除招聘信息成功: id={}", id);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteBatch(String ids) {
        int count = 0;
        for (String idStr : ids.split(",")) {
            Long id = Long.parseLong(idStr.trim());
            if (recruitPostRepository.deleteById(id)) {
                count++;
            }
        }
        log.info("批量删除招聘信息成功: ids={}, count={}", ids, count);
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(Long id, String status) {
        RecruitPostEntity entity = recruitPostRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("招聘信息不存在"));

        entity.setStatus(status);
        entity.setUpdateTime(LocalDateTime.now());

        boolean result = recruitPostRepository.updateById(entity);
        log.info("更新招聘信息状态成功: id={}, status={}", id, status);
        return result;
    }

    private void copyProperties(RecruitPostSaveDTO dto, RecruitPostEntity entity) {
        entity.setPostName(dto.getPostName());
        entity.setPostCode(dto.getPostCode());
        entity.setRecruitNum(dto.getRecruitNum());
        entity.setSalaryMin(dto.getSalaryMin());
        entity.setSalaryMax(dto.getSalaryMax());
        entity.setSalaryUnit(dto.getSalaryUnit());
        entity.setWorkAddress(dto.getWorkAddress());
        entity.setPostType(dto.getPostType());
        entity.setEducation(dto.getEducation());
        entity.setWorkExperience(dto.getWorkExperience());
        entity.setAgeRequirement(dto.getAgeRequirement());
        entity.setPostDescription(dto.getPostDescription());
        entity.setRequirements(dto.getRequirements());
        entity.setBenefits(dto.getBenefits());
        entity.setContact(dto.getContact());
        entity.setContactEmail(dto.getContactEmail());
        entity.setContactPhone(dto.getContactPhone());
        if (dto.getIsTop() != null) {
            entity.setIsTop(dto.getIsTop());
        }
        entity.setPublishStartTime(dto.getPublishStartTime());
        entity.setPublishEndTime(dto.getPublishEndTime());
        entity.setRemark(dto.getRemark());
    }
}
