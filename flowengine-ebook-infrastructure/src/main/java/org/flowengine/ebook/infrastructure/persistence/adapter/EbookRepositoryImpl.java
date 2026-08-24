package org.flowengine.ebook.infrastructure.persistence.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.ebook.domain.model.ebook.aggregate.Ebook;
import org.flowengine.ebook.domain.repository.EbookRepository;
import org.flowengine.ebook.infrastructure.persistence.converter.EbookConverter;
import org.flowengine.ebook.infrastructure.persistence.mapper.EbookMapper;
import org.flowengine.ebook.infrastructure.persistence.po.EbookPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 电子书仓储实现
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Repository
@RequiredArgsConstructor
public class EbookRepositoryImpl implements EbookRepository {

    private final EbookMapper ebookMapper;

    @Override
    public Optional<Ebook> findById(String id) {
        EbookPO po = ebookMapper.selectById(id);
        if (po == null) {
            return Optional.empty();
        }
        Ebook domain = EbookConverter.toDomain(po);
        domain.setId(Long.parseLong(po.getId()));
        return Optional.of(domain);
    }

    @Override
    public Ebook save(Ebook aggregate) {
        EbookPO po = EbookConverter.toPO(aggregate);
        if (aggregate.isNew()) {
            ebookMapper.insert(po);
            aggregate.setId(Long.parseLong(po.getId()));
        } else {
            ebookMapper.updateById(po);
        }
        return aggregate;
    }

    @Override
    public void deleteById(String id) {
        ebookMapper.deleteById(id);
    }

    @Override
    public boolean existsById(String id) {
        return ebookMapper.selectById(id) != null;
    }

    @Override
    public List<Ebook> findAll() {
        return ebookMapper.selectList(
                new LambdaQueryWrapper<EbookPO>()
                        .eq(EbookPO::getDelFlag, 0)
                        .orderByDesc(EbookPO::getCreateTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public long count() {
        return ebookMapper.selectCount(
                new LambdaQueryWrapper<EbookPO>()
                        .eq(EbookPO::getDelFlag, 0)
        );
    }

    @Override
    public List<Ebook> findByCategoryId(String categoryId) {
        return ebookMapper.selectList(
                new LambdaQueryWrapper<EbookPO>()
                        .eq(EbookPO::getCategoryId, categoryId)
                        .eq(EbookPO::getDelFlag, 0)
                        .orderByDesc(EbookPO::getCreateTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public List<Ebook> findByColumnId(String columnId) {
        return ebookMapper.selectList(
                new LambdaQueryWrapper<EbookPO>()
                        .eq(EbookPO::getColumnId, columnId)
                        .eq(EbookPO::getDelFlag, 0)
                        .orderByDesc(EbookPO::getCreateTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public List<Ebook> findByPublicFlag(String publicFlag) {
        return ebookMapper.selectList(
                new LambdaQueryWrapper<EbookPO>()
                        .eq(EbookPO::getPublicFlag, publicFlag)
                        .eq(EbookPO::getDelFlag, 0)
                        .orderByDesc(EbookPO::getCreateTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public Long countByCategoryId(String categoryId) {
        return ebookMapper.selectCount(
                new LambdaQueryWrapper<EbookPO>()
                        .eq(EbookPO::getCategoryId, categoryId)
                        .eq(EbookPO::getDelFlag, 0)
        );
    }

    @Override
    public List<Ebook> searchByTitle(String keyword) {
        return ebookMapper.selectList(
                new LambdaQueryWrapper<EbookPO>()
                        .like(EbookPO::getTitle, keyword)
                        .eq(EbookPO::getDelFlag, 0)
                        .orderByDesc(EbookPO::getCreateTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }
}
