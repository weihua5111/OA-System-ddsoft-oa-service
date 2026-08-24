package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.common.oa.OaConstants;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.OaServiceSpecialDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaServiceSpecialMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaServiceSpecialPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 服务专题管理服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaServiceSpecialDomainServiceImpl implements OaServiceSpecialDomainService {

    private final OaServiceSpecialMapper serviceSpecialMapper;
    private final OaCacheService cacheService;

    @Override
    @SuppressWarnings("unchecked")
    public IPage<Object> findServiceSpecialPage(Map<String, Object> query) {
        int pageNo = query.containsKey("pageNo") ? ((Number) query.get("pageNo")).intValue() : 1;
        int pageSize = query.containsKey("pageSize") ? ((Number) query.get("pageSize")).intValue() : 10;

        var page = serviceSpecialMapper.selectServiceSpecialPage(
                new Page<>(pageNo, pageSize),
                (String) query.get("keyword"),
                (String) query.get("comprehensiveColumnId"),
                (String) query.get("comprehensiveType"));

        log.info("ServiceSpecialPage query, total={}", page.getTotal());
        return (IPage<Object>) (IPage<?>) page;
    }

    @Override
    @SuppressWarnings("unchecked")
    public IPage<Object> findAllServiceSpecialPage(int pageNo, int pageSize) {
        var page = serviceSpecialMapper.selectAllServiceSpecialPage(new Page<>(pageNo, pageSize));
        return (IPage<Object>) (IPage<?>) page;
    }

    @Override
    public Object findServiceSpecialById(String id) {
        String cacheKey = String.valueOf(id);

        var cached = cacheService.getServiceSpecialFromL1(cacheKey);
        if (cached != null) return cached;

        var special = serviceSpecialMapper.selectById(id);
        if (special != null) {
            cacheService.setServiceSpecialToL1(cacheKey, special);
        }
        return special;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findAllServiceSpecial() {
        return (List<Object>) (List<?>) serviceSpecialMapper.selectList(null);
    }

    @Override
    @Transactional
    public Long createServiceSpecial(Map<String, Object> data, String userId) {
        String lockKey = OaConstants.LOCK_SERVICE_SPECIAL_CREATE + userId;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaServiceSpecialPO special = new OaServiceSpecialPO();
            if (data.containsKey("comprehensiveName")) special.setComprehensiveName((String) data.get("comprehensiveName"));
            if (data.containsKey("comprehensiveColumnId")) {
                Object colId = data.get("comprehensiveColumnId");
                if (colId != null) special.setComprehensiveColumnId(Long.parseLong(colId.toString()));
            }
            if (data.containsKey("comprehensiveColumnName")) special.setComprehensiveColumnName((String) data.get("comprehensiveColumnName"));
            if (data.containsKey("comprehensiveType")) special.setComprehensiveType((String) data.get("comprehensiveType"));
            if (data.containsKey("comprehensiveTypeName")) special.setComprehensiveTypeName((String) data.get("comprehensiveTypeName"));
            if (data.containsKey("comprehensiveImage")) special.setComprehensiveImage((String) data.get("comprehensiveImage"));
            if (data.containsKey("showRight")) special.setShowRight(Integer.parseInt(data.get("showRight").toString()));
            if (data.containsKey("headTitle")) special.setHeadTitle((String) data.get("headTitle"));
            if (data.containsKey("headColor")) special.setHeadColor((String) data.get("headColor"));
            if (data.containsKey("headImage")) special.setHeadImage((String) data.get("headImage"));
            if (data.containsKey("headContent")) special.setHeadContent((String) data.get("headContent"));
            if (data.containsKey("headType")) special.setHeadType((String) data.get("headType"));
            if (data.containsKey("tabType")) special.setTabType((String) data.get("tabType"));
            if (data.containsKey("rightType")) special.setRightType((String) data.get("rightType"));
            if (data.containsKey("backgroundType")) special.setBackgroundType((String) data.get("backgroundType"));
            if (data.containsKey("gradient")) special.setGradient((String) data.get("gradient"));
            if (data.containsKey("userList")) special.setUserList((String) data.get("userList"));
            if (data.containsKey("deptList")) special.setDeptList((String) data.get("deptList"));
            if (data.containsKey("roleList")) special.setRoleList((String) data.get("roleList"));

            special.setCreateBy(userId);
            special.setCreateTime(LocalDateTime.now());
            special.setUpdateBy(userId);
            special.setUpdateTime(LocalDateTime.now());
            special.setDelFlag("0");
            special.setTenantId(1L);

            serviceSpecialMapper.insert(special);
            cacheService.evictServiceSpecialCache();
            log.info("ServiceSpecial created id={}, name={}", special.getId(), special.getComprehensiveName());
            return special.getId();

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void updateServiceSpecial(Map<String, Object> data, String userId) {
        String id = String.valueOf(data.get("id"));
        String lockKey = OaConstants.LOCK_SERVICE_SPECIAL_UPDATE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaServiceSpecialPO special = serviceSpecialMapper.selectById(id);
            if (special == null) throw new ServiceException("专题不存在");

            if (data.containsKey("comprehensiveName")) special.setComprehensiveName((String) data.get("comprehensiveName"));
            if (data.containsKey("comprehensiveColumnId")) {
                Object colId = data.get("comprehensiveColumnId");
                if (colId != null) special.setComprehensiveColumnId(Long.parseLong(colId.toString()));
            }
            if (data.containsKey("comprehensiveType")) special.setComprehensiveType((String) data.get("comprehensiveType"));
            if (data.containsKey("comprehensiveImage")) special.setComprehensiveImage((String) data.get("comprehensiveImage"));
            if (data.containsKey("showRight")) special.setShowRight(Integer.parseInt(data.get("showRight").toString()));
            if (data.containsKey("headTitle")) special.setHeadTitle((String) data.get("headTitle"));
            if (data.containsKey("headColor")) special.setHeadColor((String) data.get("headColor"));
            if (data.containsKey("headImage")) special.setHeadImage((String) data.get("headImage"));
            if (data.containsKey("headContent")) special.setHeadContent((String) data.get("headContent"));
            if (data.containsKey("tabType")) special.setTabType((String) data.get("tabType"));
            if (data.containsKey("backgroundType")) special.setBackgroundType((String) data.get("backgroundType"));
            if (data.containsKey("gradient")) special.setGradient((String) data.get("gradient"));
            if (data.containsKey("userList")) special.setUserList((String) data.get("userList"));
            if (data.containsKey("deptList")) special.setDeptList((String) data.get("deptList"));
            if (data.containsKey("roleList")) special.setRoleList((String) data.get("roleList"));

            special.setUpdateBy(userId);
            special.setUpdateTime(LocalDateTime.now());
            serviceSpecialMapper.updateById(special);
            cacheService.evictServiceSpecialCache(id);
            log.info("ServiceSpecial updated id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void deleteServiceSpecial(String id, String userId) {
        String lockKey = OaConstants.LOCK_SERVICE_SPECIAL_DELETE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            serviceSpecialMapper.deleteById(id);
            cacheService.evictServiceSpecialCache(id);
            log.info("ServiceSpecial deleted id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    public long getServiceSpecialCount() {
        return serviceSpecialMapper.selectCount(null);
    }
}
