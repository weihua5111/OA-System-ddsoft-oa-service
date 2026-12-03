package org.flowengine.filemanager.infrastructure.filemanager.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.OfficePdfConversion;
import org.flowengine.filemanager.domain.model.filemanager.repository.OfficePdfConversionRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.office.FeOfficePdfConversionMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.office.FeOfficePdfConversionPO;
import org.springframework.stereotype.Repository;

/**
 * Office 转 PDF 记录仓储实现。
 *
 * <p>从 AsyncConverter / ImmediateConverter 迁入的 Mapper/PO 访问逻辑，
 * 写入字段集合与原实现逐项一致；事务仍由原 application 服务控制。</p>
 */
@Repository
@RequiredArgsConstructor
public class OfficePdfConversionRepositoryImpl implements OfficePdfConversionRepository {

    private final FeOfficePdfConversionMapper conversionMapper;

    @Override
    public OfficePdfConversion create(OfficePdfConversion record) {
        FeOfficePdfConversionPO po = toPO(record);
        conversionMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public void update(OfficePdfConversion record) {
        conversionMapper.updateById(toPO(record));
    }

    private FeOfficePdfConversionPO toPO(OfficePdfConversion model) {
        FeOfficePdfConversionPO po = new FeOfficePdfConversionPO();
        po.setId(model.getId());
        po.setTaskId(model.getTaskId());
        po.setSourceFileId(model.getSourceFileId());
        po.setSourceFileUrl(model.getSourceFileUrl());
        po.setTargetPdfUrl(model.getTargetPdfUrl());
        po.setConversionStatus(model.getConversionStatus());
        po.setErrorMsg(model.getErrorMsg());
        po.setCreateTime(model.getCreateTime());
        po.setUpdateTime(model.getUpdateTime());
        return po;
    }

    private OfficePdfConversion toDomain(FeOfficePdfConversionPO po) {
        return OfficePdfConversion.builder()
                .id(po.getId())
                .taskId(po.getTaskId())
                .sourceFileId(po.getSourceFileId())
                .sourceFileUrl(po.getSourceFileUrl())
                .targetPdfUrl(po.getTargetPdfUrl())
                .conversionStatus(po.getConversionStatus())
                .errorMsg(po.getErrorMsg())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .build();
    }
}
