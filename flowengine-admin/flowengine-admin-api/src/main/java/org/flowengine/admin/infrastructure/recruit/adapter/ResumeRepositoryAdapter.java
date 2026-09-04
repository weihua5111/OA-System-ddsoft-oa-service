package org.flowengine.admin.infrastructure.recruit.adapter;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.recruit.dto.ResumeQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.ResumeEntity;
import org.flowengine.admin.domain.model.recruit.repository.ResumeRepository;
import org.flowengine.admin.infrastructure.recruit.mapper.ResumeMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 简历仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class ResumeRepositoryAdapter implements ResumeRepository {

    private final ResumeMapper resumeMapper;

    @Override
    public Optional<ResumeEntity> findById(Long id) {
        ResumeEntity entity = resumeMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public IPage<ResumeEntity> selectPage(Page<ResumeEntity> page, ResumeQueryDTO query) {
        return resumeMapper.selectPage(page, query);
    }

    @Override
    public IPage<ResumeEntity> selectMyPage(Page<ResumeEntity> page, Long userId, ResumeQueryDTO query) {
        return resumeMapper.selectMyPage(page, userId, query);
    }

    @Override
    public List<ResumeEntity> selectByPostId(Long postId) {
        return resumeMapper.selectByPostId(postId);
    }

    @Override
    public List<ResumeEntity> selectByUserId(Long userId) {
        return resumeMapper.selectByUserId(userId);
    }

    @Override
    public Long save(ResumeEntity entity) {
        resumeMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(ResumeEntity entity) {
        return resumeMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return resumeMapper.deleteById(id) > 0;
    }

    @Override
    public Map<String, Object> countStatistics() {
        return resumeMapper.countStatistics();
    }

    @Override
    public Integer countByStatus(String status) {
        return resumeMapper.countByStatus(status);
    }

    @Override
    public Integer countTodayApply() {
        return resumeMapper.countTodayApply();
    }
}
