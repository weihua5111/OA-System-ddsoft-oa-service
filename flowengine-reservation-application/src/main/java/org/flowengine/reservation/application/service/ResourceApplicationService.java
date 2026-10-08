package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvResource;
import org.flowengine.reservation.domain.repository.FeRsvResourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 受约资源应用服务。
 * 20261007-chenweihua：P4 后台「资源管理」页（P4-28）依赖 /reservation/resource/{page,save,remove}，
 * 而 §1.4 冻结的 /reservation/resource/page 此前完全没有后端实现——DDL 有表、代码缺位。
 * 本服务补齐资源 CRUD，路径对齐 §1.4，前端无需改动。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResourceApplicationService {

    private final FeRsvResourceRepository resourceRepository;

    /** 资源分页列表 */
    public PageResultVO<FeRsvResource> page(Integer pageNum, Integer pageSize, Long serviceId,
                                          String type, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvResource> page = resourceRepository.selectPage(new Page<>(num, size), serviceId, type, keyword);
        return PageResultVO.of(page.getRecords(), page.getTotal(), num, size);
    }

    /** 资源详情 */
    public FeRsvResource detail(Long id) {
        return resourceRepository.selectById(id);
    }

    /** 保存资源（新增或更新，按 id 是否存在决定） */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvResource resource) {
        if (resource == null) {
            throw new ServiceException("资源不能为空");
        }
        if (StringUtils.isBlank(resource.getName())) {
            throw new ServiceException("资源名称不能为空");
        }
        if (StringUtils.isNotBlank(resource.getCode())
                && resourceRepository.existsByCode(resource.getCode(), resource.getId())) {
            throw new ServiceException("资源编码已存在：" + resource.getCode());
        }
        if (resource.getId() == null) {
            return resourceRepository.insert(resource);
        }
        resourceRepository.update(resource);
        return resource.getId();
    }

    /** 逻辑删除资源 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("资源主键不能为空");
        }
        resourceRepository.deleteById(id);
    }
}
