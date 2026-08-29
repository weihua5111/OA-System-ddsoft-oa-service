package org.flowengine.community.domain.service.oa;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.infrastructure.oa.mapper.OaSpecialClassifyMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaSpecialClassifyPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 专题分类管理服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaSpecialClassifyDomainServiceImpl implements OaSpecialClassifyDomainService {

    private final OaSpecialClassifyMapper specialClassifyMapper;

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findByColumnId(String columnId) {
        return (List<Object>) (List<?>) specialClassifyMapper.selectByColumnId(columnId);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findEnabledClassifies() {
        return (List<Object>) (List<?>) specialClassifyMapper.selectEnabledClassifies(1);
    }

    @Override
    public Object findClassifyById(String id) {
        return specialClassifyMapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findAllClassifies() {
        return (List<Object>) (List<?>) specialClassifyMapper.selectList(null);
    }

    @Override
    @Transactional
    public String createClassify(Map<String, Object> data, String userId) {
        OaSpecialClassifyPO classify = new OaSpecialClassifyPO();
        classify.setClassifyName((String) data.get("classifyName"));
        if (data.containsKey("columnId")) classify.setClassifyId((String) data.get("columnId"));
        if (data.containsKey("sort")) classify.setSort((Integer) data.get("sort"));
        classify.setCreateBy(userId);
        classify.setCreateTime(LocalDateTime.now());
        classify.setUpdateTime(LocalDateTime.now());
        classify.setDelFlag("0");

        specialClassifyMapper.insert(classify);
        log.info("SpecialClassify created id={}, name={}", classify.getId(), classify.getClassifyName());
        return String.valueOf(classify.getId());
    }

    @Override
    @Transactional
    public void updateClassify(String id, Map<String, Object> data, String userId) {
        OaSpecialClassifyPO classify = specialClassifyMapper.selectById(id);
        if (classify == null) throw new ServiceException("分类不存在");

        if (data.containsKey("classifyName")) classify.setClassifyName((String) data.get("classifyName"));
        if (data.containsKey("columnId")) classify.setClassifyId((String) data.get("columnId"));
        if (data.containsKey("sort")) classify.setSort((Integer) data.get("sort"));
        if (data.containsKey("status")) classify.setStatus((String) data.get("status"));

        classify.setUpdateTime(LocalDateTime.now());
        classify.setUpdateBy(userId);
        specialClassifyMapper.updateById(classify);
        log.info("SpecialClassify updated id={}", id);
    }

    @Override
    @Transactional
    public void deleteClassify(Long id) {
        specialClassifyMapper.deleteById(id);
        log.info("SpecialClassify deleted id={}", id);
    }
}
