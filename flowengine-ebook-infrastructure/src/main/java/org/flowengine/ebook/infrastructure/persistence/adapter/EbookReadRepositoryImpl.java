package org.flowengine.ebook.infrastructure.persistence.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.ebook.domain.model.ebook.aggregate.EbookRead;
import org.flowengine.ebook.domain.repository.EbookReadRepository;
import org.flowengine.ebook.infrastructure.persistence.converter.EbookConverter;
import org.flowengine.ebook.infrastructure.persistence.mapper.EbookReadMapper;
import org.flowengine.ebook.infrastructure.persistence.po.EbookReadPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 阅读记录仓储实现
 */
@Repository
@RequiredArgsConstructor
public class EbookReadRepositoryImpl implements EbookReadRepository {

    private final EbookReadMapper readMapper;

    @Override
    public Optional<EbookRead> findById(String id) {
        EbookReadPO po = readMapper.selectById(Long.parseLong(id));
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(EbookConverter.toDomain(po));
    }

    @Override
    public EbookRead save(EbookRead aggregate) {
        EbookReadPO po = EbookConverter.toPO(aggregate);
        if (aggregate.isNew()) {
            readMapper.insert(po);
        } else {
            readMapper.updateById(po);
        }
        return aggregate;
    }

    @Override
    public void deleteById(String id) {
        readMapper.deleteById(Long.parseLong(id));
    }

    @Override
    public boolean existsById(String id) {
        return readMapper.selectById(Long.parseLong(id)) != null;
    }

    @Override
    public List<EbookRead> findAll() {
        return readMapper.selectList(
                new LambdaQueryWrapper<EbookReadPO>()
                        .eq(EbookReadPO::getDelFlag, 0)
                        .orderByDesc(EbookReadPO::getReadTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public long count() {
        return readMapper.selectCount(
                new LambdaQueryWrapper<EbookReadPO>()
                        .eq(EbookReadPO::getDelFlag, 0)
        );
    }

    @Override
    public List<EbookRead> findByUserId(String userId) {
        return readMapper.selectList(
                new LambdaQueryWrapper<EbookReadPO>()
                        .eq(EbookReadPO::getUserId, userId)
                        .eq(EbookReadPO::getDelFlag, 0)
                        .orderByDesc(EbookReadPO::getReadTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public List<EbookRead> findByBookId(String bookId) {
        return readMapper.selectList(
                new LambdaQueryWrapper<EbookReadPO>()
                        .eq(EbookReadPO::getBookId, bookId)
                        .eq(EbookReadPO::getDelFlag, 0)
                        .orderByDesc(EbookReadPO::getReadTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public EbookRead findByBookIdAndUserId(String bookId, String userId) {
        EbookReadPO po = readMapper.selectOne(
                new LambdaQueryWrapper<EbookReadPO>()
                        .eq(EbookReadPO::getBookId, bookId)
                        .eq(EbookReadPO::getUserId, userId)
                        .eq(EbookReadPO::getDelFlag, 0)
                        .orderByDesc(EbookReadPO::getReadTime)
                        .last("LIMIT 1")
        );
        return po != null ? EbookConverter.toDomain(po) : null;
    }

    @Override
    public Long countByUserId(String userId) {
        return readMapper.selectCount(
                new LambdaQueryWrapper<EbookReadPO>()
                        .eq(EbookReadPO::getUserId, userId)
                        .eq(EbookReadPO::getDelFlag, 0)
        );
    }
}