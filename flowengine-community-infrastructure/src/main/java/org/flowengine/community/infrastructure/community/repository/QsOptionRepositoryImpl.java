package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.QsOptionRepository;
import org.flowengine.community.domain.model.community.aggregate.QsOption;
import org.flowengine.community.infrastructure.community.mapper.QuestionnaireOptionMapper;
import org.flowengine.community.infrastructure.community.persistence.QuestionnaireOptionPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 问卷选项仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class QsOptionRepositoryImpl implements QsOptionRepository {

    private final QuestionnaireOptionMapper questionnaireOptionMapper;

    @Override
    public Optional<QsOption> findById(Long id) {
        QuestionnaireOptionPO po = questionnaireOptionMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<QsOption> findByQuestionId(Long questionId) {
        return questionnaireOptionMapper.selectByQuestionId(questionId)
            .stream().map(this::toDomain)
            .toList();
    }

    @Override
    public QsOption save(QsOption option) {
        QuestionnaireOptionPO po = toPO(option);
        if (option.getId() == null) {
            questionnaireOptionMapper.insertOption(po);
        } else {
            questionnaireOptionMapper.updateOption(po);
        }
        return toDomain(po);
    }

    @Override
    public int batchSave(List<QsOption> options) {
        int count = 0;
        for (QsOption option : options) {
            questionnaireOptionMapper.insertOption(toPO(option));
            count++;
        }
        return count;
    }

    @Override
    public int deleteById(Long id) {
        return questionnaireOptionMapper.deleteOption(id);
    }

    @Override
    public int deleteByQuestionId(Long questionId) {
        return questionnaireOptionMapper.deleteByQuestionId(questionId);
    }

    @Override
    public int incrementSelectCount(Long id) {
        return questionnaireOptionMapper.incrementSelectCount(id);
    }

    private QsOption toDomain(QuestionnaireOptionPO po) {
        if (po == null) return null;
        QsOption option = new QsOption();
        option.setId(po.getId());
        option.setQuestionId(po.getQuestionId());
        option.setOptionContent(po.getOptionContent());
        option.setSelectCount(po.getSelectCount());
        option.setSort(po.getSort());
        option.setCreateBy(po.getCreateBy());
        option.setUpdateBy(po.getUpdateBy());
        option.setDelFlag(po.getDelFlag());
        option.setTenantCode(po.getTenantCode());
        return option;
    }

    private QuestionnaireOptionPO toPO(QsOption option) {
        if (option == null) return null;
        QuestionnaireOptionPO po = new QuestionnaireOptionPO();
        po.setId(option.getId());
        po.setQuestionId(option.getQuestionId());
        po.setOptionContent(option.getOptionContent());
        po.setSelectCount(option.getSelectCount());
        po.setSort(option.getSort());
        po.setCreateBy(option.getCreateBy());
        po.setUpdateBy(option.getUpdateBy());
        po.setDelFlag(option.getDelFlag());
        po.setTenantCode(option.getTenantCode());
        return po;
    }
}