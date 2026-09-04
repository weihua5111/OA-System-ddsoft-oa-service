package org.flowengine.admin.infrastructure.library.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.library.entity.EbookChapterPO;
import org.flowengine.admin.domain.model.library.repository.EbookChapterRepository;
import org.flowengine.admin.infrastructure.library.mapper.EbookChapterMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 电子书章节仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class EbookChapterRepositoryAdapter implements EbookChapterRepository {

    private final EbookChapterMapper ebookChapterMapper;

    @Override
    public Optional<EbookChapterPO> findById(Long id) {
        EbookChapterPO entity = ebookChapterMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<EbookChapterPO> findByEbookId(Long ebookId) {
        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getEbookId, ebookId);
        wrapper.orderByAsc(EbookChapterPO::getChapterNo);
        return ebookChapterMapper.selectList(wrapper);
    }

    @Override
    public List<EbookChapterPO> findByParentId(Long parentId) {
        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getParentId, parentId);
        wrapper.orderByAsc(EbookChapterPO::getChapterNo);
        return ebookChapterMapper.selectList(wrapper);
    }

    @Override
    public List<EbookChapterPO> findTopLevelByEbookId(Long ebookId) {
        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getEbookId, ebookId);
        wrapper.isNull(EbookChapterPO::getParentId);
        wrapper.orderByAsc(EbookChapterPO::getChapterNo);
        return ebookChapterMapper.selectList(wrapper);
    }

    @Override
    public Long save(EbookChapterPO entity) {
        ebookChapterMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(EbookChapterPO entity) {
        return ebookChapterMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return ebookChapterMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByEbookId(Long ebookId) {
        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getEbookId, ebookId);
        return ebookChapterMapper.delete(wrapper) > 0;
    }

    @Override
    public Long countByEbookId(Long ebookId) {
        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getEbookId, ebookId);
        return ebookChapterMapper.selectCount(wrapper);
    }

    @Override
    public boolean incrementViewCount(Long id) {
        EbookChapterPO entity = ebookChapterMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setViewCount(entity.getViewCount() == null ? 1 : entity.getViewCount() + 1);
        return ebookChapterMapper.updateById(entity) > 0;
    }

    @Override
    public boolean saveBatch(List<EbookChapterPO> entities) {
        for (EbookChapterPO entity : entities) {
            ebookChapterMapper.insert(entity);
        }
        return true;
    }

    @Override
    public Long sumWordCountByEbookId(Long ebookId) {
        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getEbookId, ebookId);
        List<EbookChapterPO> chapters = ebookChapterMapper.selectList(wrapper);
        return chapters.stream()
                .mapToLong(ch -> ch.getWordCount() != null ? ch.getWordCount() : 0)
                .sum();
    }
}
