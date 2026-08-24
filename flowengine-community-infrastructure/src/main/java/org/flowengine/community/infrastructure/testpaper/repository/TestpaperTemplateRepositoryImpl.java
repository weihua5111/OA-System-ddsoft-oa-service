package org.flowengine.community.infrastructure.testpaper.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.testpaper.TestpaperTemplateRepository;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperTemplate;
import org.flowengine.community.infrastructure.community.mapper.TestpaperTemplateMapper;
import org.flowengine.community.infrastructure.community.persistence.TestpaperTemplatePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 试卷模板仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class TestpaperTemplateRepositoryImpl implements TestpaperTemplateRepository {

    private final TestpaperTemplateMapper templateMapper;

    @Override
    public Optional<TestpaperTemplate> findById(Long id) {
        TestpaperTemplatePO po = templateMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<TestpaperTemplate> findByCode(String code) {
        TestpaperTemplatePO po = new TestpaperTemplatePO();
        po.setCode(code);
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TestpaperTemplatePO>()
            .eq(TestpaperTemplatePO::getCode, code);
        po = templateMapper.selectOne(wrapper);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<TestpaperTemplate> findByType(Integer type) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TestpaperTemplatePO>()
            .eq(TestpaperTemplatePO::getType, type)
            .orderByDesc(TestpaperTemplatePO::getCreateTime);
        return templateMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<TestpaperTemplate> findList(String keyword, Integer type, Integer status, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return templateMapper.selectTemplateList(keyword, type, status, offset, pageSize).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public int count(String keyword, Integer type, Integer status) {
        return templateMapper.selectTemplateCount(keyword, type, status);
    }

    @Override
    public Object findDetail(Long id) {
        return templateMapper.selectTemplateDetail(id);
    }

    @Override
    public TestpaperTemplate save(TestpaperTemplate template) {
        TestpaperTemplatePO po = toPO(template);
        if (template.getId() == null) {
            templateMapper.insert(po);
            template.setId(po.getId());
        } else {
            templateMapper.updateById(po);
        }
        return template;
    }

    @Override
    public TestpaperTemplate update(TestpaperTemplate template) {
        TestpaperTemplatePO po = toPO(template);
        templateMapper.updateById(po);
        return template;
    }

    @Override
    public void deleteById(Long id, String updateBy) {
        TestpaperTemplatePO po = new TestpaperTemplatePO();
        po.setId(id);
        po.setUpdateBy(updateBy);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("1");
        templateMapper.updateById(po);
    }

    @Override
    public int batchDelete(List<Long> ids, String updateBy) {
        int count = 0;
        for (Long id : ids) {
            deleteById(id, updateBy);
            count++;
        }
        return count;
    }

    @Override
    public void publish(Long id, String updateBy) {
        templateMapper.publish(id, updateBy);
    }

    @Override
    public void unpublish(Long id, String updateBy) {
        templateMapper.unpublish(id, updateBy);
    }

    @Override
    public TestpaperTemplate copy(Long sourceId, String name, String operatorId) {
        Optional<TestpaperTemplate> optTemplate = findById(sourceId);
        if (optTemplate.isEmpty()) {
            return new TestpaperTemplate();
        }
        TestpaperTemplate source = optTemplate.get();
        TestpaperTemplate copy = TestpaperTemplate.create(name, source.getCode() + "_copy", source.getType());
        copy.setDescription(source.getDescription());
        copy.setTotalScore(source.getTotalScore());
        copy.setPassScore(source.getPassScore());
        copy.setTimeLimit(source.getTimeLimit());
        copy.setQuestionStructure(source.getQuestionStructure());
        copy.setIsShuffle(source.getIsShuffle());
        copy.setShowAnswer(source.getShowAnswer());
        copy.setCreateBy(operatorId);
        return save(copy);
    }

    @Override
    public Object getQuestionStructure(Long templateId) {
        TestpaperTemplatePO po = templateMapper.selectById(templateId);
        if (po != null) {
            return po.getQuestionStructure();
        }
        return null;
    }

    @Override
    public void updateQuestionStructure(Long templateId, String structure, String updateBy) {
        TestpaperTemplatePO po = new TestpaperTemplatePO();
        po.setId(templateId);
        po.setQuestionStructure(structure);
        po.setUpdateBy(updateBy);
        po.setUpdateTime(LocalDateTime.now());
        templateMapper.updateById(po);
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        return templateMapper.countByCode(code, excludeId) > 0;
    }

    private TestpaperTemplate toDomain(TestpaperTemplatePO po) {
        TestpaperTemplate template = new TestpaperTemplate();
        template.setId(po.getId());
        template.setName(po.getName());
        template.setCode(po.getCode());
        template.setType(po.getType());
        template.setDescription(po.getDescription());
        template.setTotalScore(po.getTotalScore());
        template.setPassScore(po.getPassScore());
        template.setTimeLimit(po.getTimeLimit());
        template.setQuestionStructure(po.getQuestionStructure());
        template.setStatus(po.getStatus());
        template.setIsShuffle(po.getIsShuffle());
        template.setShowAnswer(po.getShowAnswer());
        template.setPublishTime(po.getPublishTime());
        template.setCreateBy(po.getCreateBy());
        template.setCreateTime(po.getCreateTime());
        template.setUpdateBy(po.getUpdateBy());
        template.setUpdateTime(po.getUpdateTime());
        template.setDelFlag(po.getDelFlag());
        return template;
    }

    private TestpaperTemplatePO toPO(TestpaperTemplate template) {
        TestpaperTemplatePO po = new TestpaperTemplatePO();
        if (template.getId() != null) {
            po.setId(template.getId());
        }
        po.setName(template.getName());
        po.setCode(template.getCode());
        po.setType(template.getType());
        po.setDescription(template.getDescription());
        po.setTotalScore(template.getTotalScore());
        po.setPassScore(template.getPassScore());
        po.setTimeLimit(template.getTimeLimit());
        po.setQuestionStructure(template.getQuestionStructure());
        po.setStatus(template.getStatus());
        po.setIsShuffle(template.getIsShuffle());
        po.setShowAnswer(template.getShowAnswer());
        po.setPublishTime(template.getPublishTime());
        po.setCreateBy(template.getCreateBy());
        po.setCreateTime(template.getCreateTime());
        po.setUpdateBy(template.getUpdateBy());
        po.setUpdateTime(template.getUpdateTime());
        po.setDelFlag(template.getDelFlag());
        return po;
    }
}
