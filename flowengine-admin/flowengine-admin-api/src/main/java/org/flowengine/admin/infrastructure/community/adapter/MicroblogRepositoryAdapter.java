package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.community.dto.MicroblogQueryDTO;
import org.flowengine.admin.application.community.vo.MicroblogVO;
import org.flowengine.admin.domain.model.community.entity.MicroblogEntity;
import org.flowengine.admin.domain.model.community.repository.MicroblogRepository;
import org.flowengine.admin.infrastructure.community.mapper.MicroblogMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 微博仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class MicroblogRepositoryAdapter implements MicroblogRepository {

    private final MicroblogMapper microblogMapper;

    @Override
    public Optional<MicroblogEntity> findById(Long id) {
        MicroblogEntity entity = microblogMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public MicroblogEntity save(MicroblogEntity entity) {
        microblogMapper.insert(entity);
        return entity;
    }

    @Override
    public boolean updateById(MicroblogEntity entity) {
        return microblogMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return microblogMapper.deleteById(id) > 0;
    }

    @Override
    public IPage<MicroblogVO> findMicroblogPage(Integer pageNo, Integer pageSize, MicroblogQueryDTO dto) {
        Page<MicroblogVO> page = new Page<>(pageNo, pageSize);
        return microblogMapper.selectMicroblogPage(page, dto);
    }

    @Override
    public IPage<MicroblogVO> findMyMicroblogPage(Integer pageNo, Integer pageSize, Long userId, MicroblogQueryDTO dto) {
        Page<MicroblogVO> page = new Page<>(pageNo, pageSize);
        return microblogMapper.selectMyMicroblogPage(page, userId, dto);
    }

    @Override
    public IPage<MicroblogVO> findFollowMicroblogPage(Integer pageNo, Integer pageSize, Long userId, MicroblogQueryDTO dto) {
        Page<MicroblogVO> page = new Page<>(pageNo, pageSize);
        return microblogMapper.selectFollowMicroblogPage(page, userId, dto);
    }
}
