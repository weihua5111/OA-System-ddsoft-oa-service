package org.flowengine.filemanager.infrastructure.filemanager.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.TempFileRef;
import org.flowengine.filemanager.domain.model.filemanager.repository.TempFileStateRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 临时态文件仓储实现。
 *
 * <p>从 application 层迁入的 Mapper/PO 访问逻辑，SQL 与调用条件与原
 * {@code FeFileTempStateService} 逐字保持一致。</p>
 */
@Repository
@RequiredArgsConstructor
public class TempFileStateRepositoryImpl implements TempFileStateRepository {

    private final FeFileManagerMapper fileManagerMapper;

    @Override
    public void markTemp(Long fileId) {
        fileManagerMapper.markTempById(fileId);
    }

    @Override
    public int markReferenced(String hrefA, String hrefB) {
        return fileManagerMapper.markReferencedByHref(hrefA, hrefB);
    }

    @Override
    public List<TempFileRef> selectExpired(LocalDateTime before, int limit) {
        List<FeFileManagerPO> pos = fileManagerMapper.selectExpiredTemp(before, limit);
        return pos.stream().map(this::toRef).collect(Collectors.toList());
    }

    @Override
    public void deleteById(Long id) {
        fileManagerMapper.deleteById(id);
    }

    private TempFileRef toRef(FeFileManagerPO po) {
        TempFileRef ref = new TempFileRef();
        ref.setId(po.getId());
        ref.setFilePath(po.getFilePath());
        ref.setFileHref(po.getFileHref());
        return ref;
    }
}
