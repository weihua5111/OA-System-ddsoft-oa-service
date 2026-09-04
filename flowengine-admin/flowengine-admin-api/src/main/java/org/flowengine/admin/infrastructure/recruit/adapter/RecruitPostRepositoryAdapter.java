package org.flowengine.admin.infrastructure.recruit.adapter;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.recruit.dto.RecruitPostQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.RecruitPostEntity;
import org.flowengine.admin.domain.model.recruit.repository.RecruitPostRepository;
import org.flowengine.admin.infrastructure.recruit.mapper.RecruitPostMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 招聘信息仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class RecruitPostRepositoryAdapter implements RecruitPostRepository {

    private final RecruitPostMapper recruitPostMapper;

    @Override
    public Optional<RecruitPostEntity> findById(Long id) {
        RecruitPostEntity entity = recruitPostMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public IPage<RecruitPostEntity> selectPage(Page<RecruitPostEntity> page, RecruitPostQueryDTO query) {
        return recruitPostMapper.selectPage(page, query);
    }

    @Override
    public List<RecruitPostEntity> selectHotList(Integer limit) {
        return recruitPostMapper.selectHotList(limit);
    }

    @Override
    public Long save(RecruitPostEntity entity) {
        recruitPostMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(RecruitPostEntity entity) {
        return recruitPostMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return recruitPostMapper.deleteById(id) > 0;
    }

    @Override
    public boolean incrementApplyNum(Long id) {
        return recruitPostMapper.incrementApplyNum(id) > 0;
    }

    @Override
    public boolean decrementApplyNum(Long id) {
        return recruitPostMapper.decrementApplyNum(id) > 0;
    }

    @Override
    public boolean incrementViewCount(Long id) {
        return recruitPostMapper.incrementViewCount(id) > 0;
    }
}
