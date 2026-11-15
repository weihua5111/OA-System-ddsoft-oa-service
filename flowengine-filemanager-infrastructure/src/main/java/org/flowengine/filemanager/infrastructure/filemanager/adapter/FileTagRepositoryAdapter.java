package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileTag;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileTagRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileTagMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileTagPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 20261115-chenweihua：P2-08 文件标签字典仓储适配器。
 */
@Component
@RequiredArgsConstructor
public class FileTagRepositoryAdapter implements FileTagRepository {

    private final FeFileTagMapper tagMapper;

    @Override
    public List<FileTag> listAll() {
        return tagMapper.selectList(new LambdaQueryWrapper<FeFileTagPO>().orderByAsc(FeFileTagPO::getTagName))
                .stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<FileTag> findByName(String tagName) {
        return Optional.ofNullable(tagMapper.selectOne(new LambdaQueryWrapper<FeFileTagPO>()
                        .eq(FeFileTagPO::getTagName, tagName).last("LIMIT 1")))
                .map(this::toDomain);
    }

    @Override
    public FileTag save(FileTag tag) {
        FeFileTagPO po = new FeFileTagPO();
        po.setId(tag.getId());
        po.setTagName(tag.getTagName());
        po.setColor(tag.getColor());
        po.setCreateBy(tag.getCreateBy());
        po.setCreateTime(tag.getCreateTime());
        po.setTenantId(tag.getTenantId());
        if (po.getId() == null) {
            tagMapper.insert(po);
        } else {
            tagMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public int deleteById(Long id) {
        return tagMapper.deleteById(id);
    }

    private FileTag toDomain(FeFileTagPO po) {
        return FileTag.builder()
                .id(po.getId()).tagName(po.getTagName()).color(po.getColor())
                .createBy(po.getCreateBy()).createTime(po.getCreateTime()).tenantId(po.getTenantId())
                .build();
    }
}