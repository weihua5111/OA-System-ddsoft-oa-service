package org.flowengine.community.domain.service.oa;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.infrastructure.oa.mapper.OaSpecialColumnMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaSpecialColumnPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 专题栏目管理服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaSpecialColumnDomainServiceImpl implements OaSpecialColumnDomainService {

    private final OaSpecialColumnMapper specialColumnMapper;

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findEnabledColumns() {
        return (List<Object>) (List<?>) specialColumnMapper.selectEnabledColumns(1);
    }

    @Override
    public Object findColumnById(String id) {
        return specialColumnMapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findAllColumns() {
        return (List<Object>) (List<?>) specialColumnMapper.selectList(null);
    }

    @Override
    @Transactional
    public String createColumn(Map<String, Object> data, String userId) {
        OaSpecialColumnPO column = new OaSpecialColumnPO();
        column.setColumnName((String) data.get("columnName"));
        column.setStatus("0");
        column.setCreateBy(userId);
        column.setCreateTime(LocalDateTime.now());
        column.setUpdateTime(LocalDateTime.now());
        column.setDelFlag("0");

        specialColumnMapper.insert(column);
        log.info("SpecialColumn created id={}, name={}", column.getId(), column.getColumnName());
        return String.valueOf(column.getId());
    }

    @Override
    @Transactional
    public void updateColumn(String id, Map<String, Object> data, String userId) {
        OaSpecialColumnPO column = specialColumnMapper.selectById(id);
        if (column == null) throw new ServiceException("栏目不存在");

        if (data.containsKey("columnName")) column.setColumnName((String) data.get("columnName"));
        if (data.containsKey("columnCode")) column.setColumnCode((String) data.get("columnCode"));
        if (data.containsKey("sort")) column.setSort((Integer) data.get("sort"));
        if (data.containsKey("status")) column.setStatus((String) data.get("status"));

        column.setUpdateTime(LocalDateTime.now());
        column.setUpdateBy(userId);
        specialColumnMapper.updateById(column);
        log.info("SpecialColumn updated id={}", id);
    }

    @Override
    @Transactional
    public void deleteColumn(Long id) {
        specialColumnMapper.deleteById(id);
        log.info("SpecialColumn deleted id={}", id);
    }
}
