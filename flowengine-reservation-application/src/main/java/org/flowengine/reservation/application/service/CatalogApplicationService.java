package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvCatalog;
import org.flowengine.reservation.domain.repository.FeRsvCatalogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 场景配置包应用服务。
 * 20261007-chenweihua：D-1 补齐 /reservation/catalog/{page,save,remove}，对齐 §1.4 冻结契约。
 * 此前 fe_rsv_catalog 整表后端缺失（无实体/仓储/服务/控制器），后台「场景配置包」页整体 404。
 *
 * <p><b>code 是 NOT NULL 列但后台页不维护</b>：新增时若前端未给 code，由本服务自动生成
 * 一个唯一编码（CAT- + 随机串），避免落库违反非空约束。
 *
 * <p><b>pack 是场景级配置整包</b>：管理页（AdminCrud）只暴露 name 编辑，不发送 pack；
 * 更新时保留存量 pack/version/applyCount/status，避免被 null 覆盖导致配置丢失。
 * 前端发送的 remark 字段本表无对应列，Jackson 绑定实体时已静默丢弃。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogApplicationService {

    private final FeRsvCatalogRepository catalogRepository;

    /** 分页查配置包 */
    public PageResultVO<FeRsvCatalog> page(Integer pageNum, Integer pageSize, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvCatalog> result = catalogRepository.selectPage(new Page<>(num, size), keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }

    /** 配置包详情 */
    public FeRsvCatalog detail(Long id) {
        return catalogRepository.selectById(id);
    }

    /** 保存配置包（新增或更新） */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvCatalog catalog) {
        if (catalog == null) {
            throw new ServiceException("配置包不能为空");
        }
        if (StringUtils.isBlank(catalog.getName())) {
            throw new ServiceException("配置包名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        if (catalog.getId() == null) {
            catalog.setVersion(catalog.getVersion() == null ? 1 : catalog.getVersion());
            catalog.setApplyCount(catalog.getApplyCount() == null ? 0 : catalog.getApplyCount());
            catalog.setStatus(StringUtils.isBlank(catalog.getStatus()) ? "0" : catalog.getStatus());
            catalog.setDelFlag("0");
            if (StringUtils.isBlank(catalog.getCode())) {
                catalog.setCode(generateCode());
            }
            catalog.setCreateTime(now);
            catalog.setUpdateTime(now);
            return catalogRepository.insert(catalog);
        }
        // 更新：保留 pack/version/applyCount/status/delFlag 等不被前端覆盖的列
        FeRsvCatalog existing = catalogRepository.selectById(catalog.getId());
        if (existing == null) {
            throw new ServiceException("配置包不存在或已删除");
        }
        existing.setName(catalog.getName());
        if (StringUtils.isNotBlank(catalog.getCode())) {
            existing.setCode(catalog.getCode());
        }
        if (StringUtils.isNotBlank(catalog.getPack())) {
            existing.setPack(catalog.getPack());
        }
        existing.setUpdateTime(now);
        catalogRepository.update(existing);
        return existing.getId();
    }

    /** 逻辑删除配置包 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("配置包主键不能为空");
        }
        catalogRepository.deleteById(id);
    }

    private String generateCode() {
        return "CAT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
