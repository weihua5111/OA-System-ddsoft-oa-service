package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.community.vo.MicroblogCommentVO;
import org.flowengine.admin.domain.model.community.entity.MicroblogCommentEntity;
import org.flowengine.admin.domain.model.community.repository.MicroblogCommentRepository;
import org.flowengine.admin.infrastructure.community.mapper.MicroblogCommentMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 微博评论仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class MicroblogCommentRepositoryAdapter implements MicroblogCommentRepository {

    private final MicroblogCommentMapper microblogCommentMapper;

    @Override
    public Optional<MicroblogCommentEntity> findById(Long id) {
        MicroblogCommentEntity entity = microblogCommentMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<MicroblogCommentEntity> findByMicroblogId(Long microblogId) {
        LambdaQueryWrapper<MicroblogCommentEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogCommentEntity::getMicroblogId, microblogId);
        wrapper.orderByAsc(MicroblogCommentEntity::getCreateTime);
        return microblogCommentMapper.selectList(wrapper);
    }

    @Override
    public List<MicroblogCommentEntity> findTopLevelByMicroblogId(Long microblogId) {
        LambdaQueryWrapper<MicroblogCommentEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogCommentEntity::getMicroblogId, microblogId);
        wrapper.isNull(MicroblogCommentEntity::getReplyId);
        wrapper.orderByAsc(MicroblogCommentEntity::getCreateTime);
        return microblogCommentMapper.selectList(wrapper);
    }

    @Override
    public List<MicroblogCommentEntity> findByReplyId(Long replyId) {
        LambdaQueryWrapper<MicroblogCommentEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogCommentEntity::getReplyId, replyId);
        wrapper.orderByAsc(MicroblogCommentEntity::getCreateTime);
        return microblogCommentMapper.selectList(wrapper);
    }

    @Override
    public List<MicroblogCommentEntity> findByUserId(Long userId) {
        LambdaQueryWrapper<MicroblogCommentEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogCommentEntity::getUserId, userId);
        wrapper.orderByDesc(MicroblogCommentEntity::getCreateTime);
        return microblogCommentMapper.selectList(wrapper);
    }

    @Override
    public Long countByMicroblogId(Long microblogId) {
        LambdaQueryWrapper<MicroblogCommentEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogCommentEntity::getMicroblogId, microblogId);
        return microblogCommentMapper.selectCount(wrapper);
    }

    @Override
    public Long save(MicroblogCommentEntity entity) {
        microblogCommentMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(MicroblogCommentEntity entity) {
        return microblogCommentMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return microblogCommentMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByMicroblogId(Long microblogId) {
        LambdaQueryWrapper<MicroblogCommentEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogCommentEntity::getMicroblogId, microblogId);
        return microblogCommentMapper.delete(wrapper) > 0;
    }

    @Override
    public IPage<MicroblogCommentVO> findCommentPage(Integer pageNo, Integer pageSize, Long microblogId) {
        Page<MicroblogCommentVO> page = new Page<>(pageNo, pageSize);
        return microblogCommentMapper.selectCommentPage(page, microblogId);
    }
}
