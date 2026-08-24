package org.flowengine.infrastructure.form.persistence;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.flowengine.domain.model.form.repository.FormWarningRepository;
import org.flowengine.domain.model.form.vo.FormDesignWarningVO;
import org.flowengine.infrastructure.form.mapper.FormWarningMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 表单预警仓储实现 - FormWarning操作
 * 按领域对象拆分，单一职责
 *
 * @author 陈伟华 Refactor
 */
@Repository
@RequiredArgsConstructor
public class FormWarningRepositoryImpl implements FormWarningRepository {

    private static final Logger log = LoggerFactory.getLogger(FormWarningRepositoryImpl.class);

    private final FormWarningMapper warningMapper;

    @Override
    public List<FormDesignWarningVO> findByFormId(Integer formId) {
        List<FormWarningPO> list = warningMapper.selectByFormId(formId);
        return list.stream().map(this::convertToWarningVO).toList();
    }

    @Override
    public boolean saveWarnings(Integer formId, List<FormDesignWarningVO> warnings) {
        if (warnings == null || warnings.isEmpty()) {
            return true;
        }
        warningMapper.deleteByFormId(formId);
        List<FormWarningPO> poList = warnings.stream().map(w -> {
            FormWarningPO po = new FormWarningPO();
            po.setFormDesignId(formId);
            po.setName(w.getName());
            po.setMinNum(w.getMinNum());
            po.setMaxNum(w.getMaxNum());
            po.setUserName(w.getUserName());
            po.setUserList(w.getUserList());
            po.setColor(w.getColor());
            po.setDelFlag(0);
            po.setCreateTime(LocalDateTime.now());
            return po;
        }).toList();
        warningMapper.insertBatch(poList);
        return true;
    }

    @Override
    public boolean deleteByFormId(Integer formId) {
        return warningMapper.deleteByFormId(formId) > 0;
    }

    private FormDesignWarningVO convertToWarningVO(FormWarningPO po) {
        return FormDesignWarningVO.builder()
                .id(po.getId() != null ? po.getId().toString() : null)
                .formDesignId(po.getFormDesignId() != null ? po.getFormDesignId().toString() : null)
                .name(po.getName())
                .minNum(po.getMinNum())
                .maxNum(po.getMaxNum())
                .userName(po.getUserName())
                .userList(po.getUserList())
                .color(po.getColor())
                .build();
    }
}
