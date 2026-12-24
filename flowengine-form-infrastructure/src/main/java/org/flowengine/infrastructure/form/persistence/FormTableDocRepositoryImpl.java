package org.flowengine.infrastructure.form.persistence;

import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.form.aggregate.FormTableDoc;
import org.flowengine.domain.model.form.aggregate.FormTableDocContent;
import org.flowengine.domain.model.form.repository.FormTableDocRepository;
import org.flowengine.infrastructure.form.mapper.FormTableDocContentMapper;
import org.flowengine.infrastructure.form.mapper.FormTableDocMapper;
import org.springframework.stereotype.Repository;

/**
 * 表单数据表文档仓储实现：同一调用内顺序写入文档头与内容行（事务由应用服务控制）。
 */
@Repository
@RequiredArgsConstructor
public class FormTableDocRepositoryImpl implements FormTableDocRepository {

    private final FormTableDocMapper docMapper;
    private final FormTableDocContentMapper contentMapper;

    @Override
    public FormTableDoc saveWithContent(FormTableDoc doc, FormTableDocContent content) {
        FormTableDocPO docPO = toDocPO(doc);
        docMapper.insert(docPO);
        FormTableDoc saved = toDoc(docPO);
        if (content != null) {
            FormTableDocContentPO contentPO = toContentPO(content);
            contentPO.setDocId(saved.getId());
            contentMapper.insert(contentPO);
        }
        return saved;
    }

    private static FormTableDoc toDoc(FormTableDocPO po) {
        if (po == null) {
            return null;
        }
        return FormTableDoc.builder()
                .id(po.getId())
                .docName(po.getDocName())
                .docType(po.getDocType())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .tenantId(po.getTenantId())
                .build();
    }

    private static FormTableDocPO toDocPO(FormTableDoc doc) {
        FormTableDocPO po = new FormTableDocPO();
        po.setId(doc.getId());
        po.setDocName(doc.getDocName());
        po.setDocType(doc.getDocType());
        po.setCreateBy(doc.getCreateBy());
        po.setCreateTime(doc.getCreateTime());
        po.setUpdateBy(doc.getUpdateBy());
        po.setUpdateTime(doc.getUpdateTime());
        po.setDelFlag(doc.getDelFlag());
        po.setTenantId(doc.getTenantId());
        return po;
    }

    private static FormTableDocContentPO toContentPO(FormTableDocContent content) {
        FormTableDocContentPO po = new FormTableDocContentPO();
        po.setId(content.getId());
        po.setDocId(content.getDocId());
        po.setContent(content.getContent());
        po.setCreateBy(content.getCreateBy());
        po.setCreateTime(content.getCreateTime());
        po.setUpdateBy(content.getUpdateBy());
        po.setUpdateTime(content.getUpdateTime());
        po.setDelFlag(content.getDelFlag());
        po.setTenantId(content.getTenantId());
        return po;
    }
}
