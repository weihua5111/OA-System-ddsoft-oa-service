package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.vo.WorkSpecialVO;
import org.flowengine.community.common.oa.OaConstants;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.OaWorkSpecialDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaWorkSpecialMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaWorkSpecialPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 办事专题管理服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaWorkSpecialDomainServiceImpl implements OaWorkSpecialDomainService {

    private final OaWorkSpecialMapper workSpecialMapper;
    private final OaCacheService cacheService;

    @Override
    public IPage<WorkSpecialVO> findWorkSpecialPage(Map<String, Object> query) {
        int pageNo = query.containsKey("pageNo") ? ((Number) query.get("pageNo")).intValue() : 1;
        int pageSize = query.containsKey("pageSize") ? ((Number) query.get("pageSize")).intValue() : 10;

        var page = workSpecialMapper.selectWorkSpecialPage(
                new Page<>(pageNo, pageSize),
                (String) query.get("keyword"),
                (String) query.get("columnId"),
                (String) query.get("type"));

        log.info("WorkSpecialPage query, total={}", page.getTotal());
        return (IPage<WorkSpecialVO>) (IPage<?>) page;
    }

    @Override
    public IPage<WorkSpecialVO> findAllWorkSpecialPage(int pageNo, int pageSize) {
        var page = workSpecialMapper.selectAllWorkSpecialPage(new Page<>(pageNo, pageSize));
        return (IPage<WorkSpecialVO>) (IPage<?>) page;
    }

    @Override
    public WorkSpecialVO findWorkSpecialById(String id) {
        String cacheKey = String.valueOf(id);

        var cached = cacheService.getWorkSpecialFromL1(cacheKey);
        if (cached != null) return (WorkSpecialVO) cached;

        OaWorkSpecialPO po = workSpecialMapper.selectById(id);
        if (po != null) {
            WorkSpecialVO vo = poToVo(po);
            cacheService.setWorkSpecialToL1(cacheKey, vo);
            return vo;
        }
        return null;
    }

    @Override
    public List<WorkSpecialVO> findAllWorkSpecial() {
        return workSpecialMapper.selectList(null).stream()
                .map(this::poToVo).toList();
    }

    @Override
    @Transactional
    public String createWorkSpecial(Map<String, Object> data, String userId) {
        String lockKey = OaConstants.LOCK_WORK_SPECIAL_CREATE + userId;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaWorkSpecialPO special = new OaWorkSpecialPO();
            if (data.containsKey("name")) special.setName((String) data.get("name"));
            if (data.containsKey("columnId")) special.setColumnId((String) data.get("columnId"));
            if (data.containsKey("columnName")) special.setColumnName((String) data.get("columnName"));
            if (data.containsKey("type")) special.setType((String) data.get("type"));
            if (data.containsKey("typeName")) special.setTypeName((String) data.get("typeName"));
            if (data.containsKey("logo")) special.setLogo((String) data.get("logo"));
            if (data.containsKey("image")) special.setImage((String) data.get("image"));
            if (data.containsKey("applicationId")) special.setApplicationId((String) data.get("applicationId"));
            if (data.containsKey("classification")) special.setClassification((String) data.get("classification"));

            special.setCreateBy(userId);
            special.setCreateTime(LocalDateTime.now());
            special.setUpdateBy(userId);
            special.setUpdateTime(LocalDateTime.now());
            special.setDelFlag("0");
            special.setTenantId(1L);

            workSpecialMapper.insert(special);
            cacheService.evictWorkSpecialCache();
            log.info("WorkSpecial created id={}, name={}", special.getId(), special.getName());
            return String.valueOf(special.getId());

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void updateWorkSpecial(Map<String, Object> data, String userId) {
        String id = String.valueOf(data.get("id"));
        String lockKey = OaConstants.LOCK_WORK_SPECIAL_UPDATE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaWorkSpecialPO special = workSpecialMapper.selectById(id);
            if (special == null) throw new ServiceException("专题不存在");

            if (data.containsKey("name")) special.setName((String) data.get("name"));
            if (data.containsKey("columnId")) special.setColumnId((String) data.get("columnId"));
            if (data.containsKey("columnName")) special.setColumnName((String) data.get("columnName"));
            if (data.containsKey("type")) special.setType((String) data.get("type"));
            if (data.containsKey("typeName")) special.setTypeName((String) data.get("typeName"));
            if (data.containsKey("logo")) special.setLogo((String) data.get("logo"));
            if (data.containsKey("image")) special.setImage((String) data.get("image"));
            if (data.containsKey("applicationId")) special.setApplicationId((String) data.get("applicationId"));
            if (data.containsKey("classification")) special.setClassification((String) data.get("classification"));

            special.setUpdateBy(userId);
            special.setUpdateTime(LocalDateTime.now());
            workSpecialMapper.updateById(special);
            cacheService.evictWorkSpecialCache(id);
            log.info("WorkSpecial updated id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void deleteWorkSpecial(String id, String userId) {
        String lockKey = OaConstants.LOCK_WORK_SPECIAL_DELETE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            workSpecialMapper.deleteById(id);
            cacheService.evictWorkSpecialCache(id);
            log.info("WorkSpecial deleted id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    public long getWorkSpecialCount() {
        return workSpecialMapper.selectCount(null);
    }

    private WorkSpecialVO poToVo(OaWorkSpecialPO po) {
        if (po == null) return null;
        WorkSpecialVO vo = new WorkSpecialVO();
        vo.setId(po.getId() != null ? String.valueOf(po.getId()) : null);
        vo.setName(po.getName());
        vo.setColumnId(po.getColumnId());
        vo.setColumnName(po.getColumnName());
        vo.setType(po.getType());
        vo.setTypeName(po.getTypeName());
        vo.setLogo(po.getLogo());
        vo.setImage(po.getImage());
        vo.setDefaultApp(po.getDefaultApp());
        vo.setApplicationId(po.getApplicationId());
        vo.setClassification(po.getClassification());
        vo.setBackgroundType(po.getBackgroundType());
        vo.setGradient(po.getGradient());
        vo.setShowRight(po.getShowRight());
        vo.setMenuId(po.getMenuId());
        vo.setStyle(po.getStyle());
        vo.setRoleButton(po.getRoleButton());
        vo.setUserList(po.getUserList());
        vo.setDeptList(po.getDeptList());
        vo.setRoleList(po.getRoleList());
        vo.setCreateBy(po.getCreateBy());
        vo.setCreateTime(po.getCreateTime() != null ? po.getCreateTime().toString() : null);
        vo.setUpdateBy(po.getUpdateBy());
        vo.setUpdateTime(po.getUpdateTime() != null ? po.getUpdateTime().toString() : null);
        return vo;
    }
}
