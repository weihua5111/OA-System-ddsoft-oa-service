package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppClassifyService;
import org.flowengine.admin.application.dto.AppClassifyPageDTO;
import org.flowengine.admin.application.vo.AppClassifyTreeVO;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.AppClassifyEntity;
import org.flowengine.admin.infrastructure.business.mapper.AppClassifyMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 应用分类服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppClassifyServiceImpl implements AppClassifyService {

    private final AppClassifyMapper appClassifyMapper;

    @Override
    public PageVO<AppClassifyEntity> page(AppClassifyPageDTO dto) {
        // 兼容前端传入的 pageNo 参数
        int pageNum = (dto.getPageNo() != null) ? dto.getPageNo() : dto.getPageNum();
        int pageSize = (dto.getPageSizeParam() != null) ? dto.getPageSizeParam() : dto.getPageSize();
        Page<AppClassifyEntity> page = new Page<>(pageNum, pageSize);
        // 20261105-chenweihua：分页本身是通的（DTO 直接绑定 pageNum/pageSize，另有 pageNo/pageSizeParam 兼容字段，
        // PaginationInnerInterceptor 已在 MybatisPlusConfig#sqlSessionFactory 的 setPlugins 上挂载，dialect 由连接自动识别）。
        // 真正的问题是 DTO 声明了 type/parentId/status 三个条件却从未拼进 wrapper：调用方传了等于没传，
        // 接口静默返回全量，前端按状态/父级筛选时看起来就是「筛选不生效」。这里把声明过的条件补齐。
        LambdaQueryWrapper<AppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(dto.getClassifyName()), AppClassifyEntity::getClassifyName, dto.getClassifyName())
               .like(StringUtils.hasText(dto.getClassifyCode()), AppClassifyEntity::getClassifyCode, dto.getClassifyCode())
               .eq(StringUtils.hasText(dto.getType()), AppClassifyEntity::getType, dto.getType())
               .eq(dto.getStatus() != null, AppClassifyEntity::getStatus, dto.getStatus())
               // 一级分类在现网数据里 parentId 有 0 和 NULL 两种写法（口径同 getTreeByBusinessType），
               // 按 0 查一级时两者都要命中，否则历史数据会漏；按非 0 查子级时走普通等值
               .and(dto.getParentId() != null && dto.getParentId() == 0L,
                    w -> w.isNull(AppClassifyEntity::getParentId).or().eq(AppClassifyEntity::getParentId, 0L))
               .eq(dto.getParentId() != null && dto.getParentId() != 0L, AppClassifyEntity::getParentId, dto.getParentId())
               .orderByAsc(AppClassifyEntity::getSort)
               .orderByDesc(AppClassifyEntity::getCreateTime);
        Page<AppClassifyEntity> result = appClassifyMapper.selectPage(page, wrapper);
        return PageVO.of(result.getRecords(), result.getTotal(), (long) pageNum, (long) pageSize);
    }

    @Override
    public List<AppClassifyEntity> list() {
        LambdaQueryWrapper<AppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(AppClassifyEntity::getSort);
        return appClassifyMapper.selectList(wrapper);
    }

    @Override
    public List<AppClassifyEntity> listShow() {
        LambdaQueryWrapper<AppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        // 20261105-chenweihua：原先这里写的是 eq(status, 1)，误把 1 当成启用值，
        // 实际 1=停用，导致「显示分类」只返回已停用的分类。统一改用常量，避免再被魔法值误导。
        wrapper.eq(AppClassifyEntity::getStatus, AppClassifyEntity.STATUS_ENABLED)
               .orderByAsc(AppClassifyEntity::getSort);
        return appClassifyMapper.selectList(wrapper);
    }

    @Override
    public List<AppClassifyEntity> listForAppPage() {
        LambdaQueryWrapper<AppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        // 只按开关过滤，不再叠加 status：本表 status 默认值为 1 且存量多为 1，
        // 按项目口径 1=停用，一旦叠加会把管理员刚开启的分类全部过滤掉。
        wrapper.eq(AppClassifyEntity::getShowInApps, "1")
               .orderByAsc(AppClassifyEntity::getSort);
        return appClassifyMapper.selectList(wrapper);
    }

    @Override
    public List<AppClassifyTreeVO> getTree() {
        List<AppClassifyEntity> allList = listShow();
        return buildTree(allList, 0L);
    }

    private List<AppClassifyTreeVO> buildTree(List<AppClassifyEntity> allList, Long parentId) {
        List<AppClassifyTreeVO> tree = new ArrayList<>();
        for (AppClassifyEntity entity : allList) {
            if (entity.getParentId() != null && entity.getParentId().equals(parentId)) {
                AppClassifyTreeVO vo = convertToTreeVO(entity);
                vo.setChildren(buildTree(allList, entity.getId()));
                tree.add(vo);
            }
        }
        return tree;
    }

    private AppClassifyTreeVO convertToTreeVO(AppClassifyEntity entity) {
        AppClassifyTreeVO vo = new AppClassifyTreeVO();
        vo.setId(entity.getId());
        vo.setClassifyName(entity.getClassifyName());
        vo.setClassifyCode(entity.getClassifyCode());
        vo.setType(entity.getType());
        vo.setBusinessType(entity.getBusinessType());
        vo.setIcon(entity.getIcon());
        vo.setColor(entity.getBackgroundColor());
        vo.setParentId(entity.getParentId());
        vo.setSort(entity.getSort());
        vo.setStatus(entity.getStatus());
        vo.setIsShow(entity.getShowFlag() != null && entity.getShowFlag() == 1 ? "1" : "0");
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }

    @Override
    public AppClassifyEntity getById(Long id) {
        return appClassifyMapper.selectById(id);
    }

    @Override
    public List<AppClassifyTreeVO> getChildrenByParentId(Long parentId) {
        LambdaQueryWrapper<AppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppClassifyEntity::getParentId, parentId)
               .orderByAsc(AppClassifyEntity::getSort);
        List<AppClassifyEntity> list = appClassifyMapper.selectList(wrapper);
        return list.stream().map(this::convertToTreeVO).collect(Collectors.toList());
    }

    @Override
    public List<AppClassifyEntity> listByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return appClassifyMapper.selectBatchIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveClassify(Object dto) {
        if (!(dto instanceof org.flowengine.admin.application.dto.AppClassifySaveDTO saveDto)) {
            return;
        }

        // 精度丢失兜底：在所有数据库操作前，先用 classifyCode 找到数据库中真实记录的 ID
        if (saveDto.getId() != null && StringUtils.hasText(saveDto.getClassifyCode())) {
            List<AppClassifyEntity> byCode = appClassifyMapper.selectByCode(saveDto.getClassifyCode());
            if (!byCode.isEmpty()) {
                AppClassifyEntity existing = byCode.get(0);
                saveDto.setId(existing.getId());
            }
        }

        AppClassifyEntity entity;
        if (saveDto.getId() != null) {
            entity = appClassifyMapper.selectById(saveDto.getId());
            if (entity == null) {
                throw new RuntimeException("分类不存在，id=" + saveDto.getId());
            }
        } else {
            entity = new AppClassifyEntity();
        }
        entity.setClassifyName(saveDto.getClassifyName());
        entity.setClassifyCode(saveDto.getClassifyCode());
        entity.setType(saveDto.getType());
        entity.setBusinessType(saveDto.getBusinessType());
        entity.setParentId(saveDto.getParentId());
        entity.setSort(saveDto.getSort());
        entity.setIcon(saveDto.getIcon());
        entity.setBackgroundColor(saveDto.getBackgroundColor());
        entity.setStatus(saveDto.getStatus());
        entity.setShowFlag(saveDto.getShowFlag());
        // 「在应用页面显示」不传时不动该列：编辑保留原值，新建由数据库默认值 0 兜底。
        // 业务分类页做状态/排序等局部保存时不带此字段，若这里无条件 set(null) 会把开关清掉。
        if (saveDto.getShowInApps() != null) {
            entity.setShowInApps(saveDto.getShowInApps());
        }
        entity.setRemark(saveDto.getRemark());
        if (!StringUtils.hasText(entity.getClassifyCode())) {
            entity.setClassifyCode(generateClassifyCode());
        }
        if (entity.getId() != null) {
            entity.setUpdateTime(java.time.LocalDateTime.now());
            appClassifyMapper.updateById(entity);
        } else {
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            entity.setCreateTime(now);
            entity.setUpdateTime(now);
            appClassifyMapper.insert(entity);
        }
    }

    private String generateClassifyCode() {
        return "C" + System.currentTimeMillis();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteClassify(Long id) {
        // 检查是否存在未删除的子分类
        LambdaQueryWrapper<AppClassifyEntity> childWrapper = new LambdaQueryWrapper<>();
        childWrapper.eq(AppClassifyEntity::getParentId, id);
        long childCount = appClassifyMapper.selectCount(childWrapper);
        if (childCount > 0) {
            throw new RuntimeException("该分类下存在子分类，请先删除子分类");
        }
        return appClassifyMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBatch(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        // 批量删除时也要检查每个分类是否有子分类
        for (Long id : ids) {
            LambdaQueryWrapper<AppClassifyEntity> childWrapper = new LambdaQueryWrapper<>();
            childWrapper.eq(AppClassifyEntity::getParentId, id);
            long childCount = appClassifyMapper.selectCount(childWrapper);
            if (childCount > 0) {
                AppClassifyEntity entity = appClassifyMapper.selectById(id);
                String name = entity != null ? entity.getClassifyName() : "ID:" + id;
                throw new RuntimeException("分类【" + name + "】下存在子分类，请先删除子分类");
            }
        }
        return appClassifyMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    public boolean checkCodeUniqueByString(String classifyCode, String excludeIdStr) {
        if (!StringUtils.hasText(classifyCode)) {
            return true;
        }
        // 修复：如果 excludeIdStr 为 null、undefined 字符串或空字符串，跳过排除检查
        if (!org.springframework.util.StringUtils.hasText(excludeIdStr) || "undefined".equals(excludeIdStr) || "null".equals(excludeIdStr)) {
            List<AppClassifyEntity> list = appClassifyMapper.selectByCode(classifyCode);
            return list.isEmpty();
        }
        List<AppClassifyEntity> list = appClassifyMapper.selectByCode(classifyCode);
        if (list.isEmpty()) {
            return true;
        }
        // 检查是否所有记录的ID都不匹配 excludeId（即是否有"其他"记录）
        boolean hasOtherRecord = list.stream()
                .anyMatch(e -> !String.valueOf(e.getId()).equals(excludeIdStr));
        return !hasOtherRecord;
    }

    @Override
    public boolean checkNameUniqueByString(String classifyName, String excludeIdStr) {
        if (!StringUtils.hasText(classifyName)) {
            return true;
        }
        // 修复：如果 excludeIdStr 为 null、undefined 字符串或空字符串，跳过排除检查
        if (!org.springframework.util.StringUtils.hasText(excludeIdStr) || "undefined".equals(excludeIdStr) || "null".equals(excludeIdStr)) {
            List<AppClassifyEntity> list = appClassifyMapper.selectByName(classifyName);
            return list.isEmpty();
        }
        List<AppClassifyEntity> list = appClassifyMapper.selectByName(classifyName);
        if (list.isEmpty()) {
            return true;
        }
        boolean hasOtherRecord = list.stream()
                .anyMatch(e -> !String.valueOf(e.getId()).equals(excludeIdStr));
        return !hasOtherRecord;
    }

    @Override
    public List<AppClassifyTreeVO> getTreeByBusinessType(String businessType) {
        // 先查询满足条件的顶级分类（状态正常 且 business_type 匹配）
        LambdaQueryWrapper<AppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppClassifyEntity::getStatus, AppClassifyEntity.STATUS_ENABLED)
               .eq(org.springframework.util.StringUtils.hasText(businessType), AppClassifyEntity::getBusinessType, businessType)
               // 顶级分类：parentId 为 null 或 0
               .and(w -> w.isNull(AppClassifyEntity::getParentId).or().eq(AppClassifyEntity::getParentId, 0L))
               .orderByAsc(AppClassifyEntity::getSort);
        List<AppClassifyEntity> topLevelList = appClassifyMapper.selectList(wrapper);

        if (topLevelList.isEmpty()) {
            return List.of();
        }

        // 查询所有状态正常的分类（用于构建子树）
        LambdaQueryWrapper<AppClassifyEntity> allWrapper = new LambdaQueryWrapper<>();
        allWrapper.eq(AppClassifyEntity::getStatus, AppClassifyEntity.STATUS_ENABLED)
                  .orderByAsc(AppClassifyEntity::getSort);
        List<AppClassifyEntity> allList = appClassifyMapper.selectList(allWrapper);

        // 为每个顶级分类构建完整的子树
        List<AppClassifyTreeVO> result = new ArrayList<>();
        for (AppClassifyEntity topLevel : topLevelList) {
            AppClassifyTreeVO vo = convertToTreeVO(topLevel);
            vo.setChildren(buildTree(allList, topLevel.getId()));
            result.add(vo);
        }
        return result;
    }

    @Override
    public boolean checkBusinessTypeUnique(String businessType, Long excludeId) {
        // 20261105-chenweihua：恢复真实校验。
        // 这里原先无条件 return true（注释写着「禁用业务类型唯一性检查」），接口永远返回「唯一」，
        // 一级分类的业务类型重复根本拦不住（现网 9 条一级分类同为「表单」就是这么攒出来的）。
        // 口径：只约束一级分类（parentId 为 NULL 或 0，与 getTreeByBusinessType 保持一致），
        // 子分类允许与父级/兄弟同类型；excludeId 供编辑场景排除自身；
        // 已逻辑删除的记录由 @TableLogic 自动过滤，不占用业务类型。
        if (!StringUtils.hasText(businessType)) {
            return true;
        }
        LambdaQueryWrapper<AppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppClassifyEntity::getBusinessType, businessType)
               .and(w -> w.isNull(AppClassifyEntity::getParentId).or().eq(AppClassifyEntity::getParentId, 0L))
               .ne(excludeId != null, AppClassifyEntity::getId, excludeId);
        Long count = appClassifyMapper.selectCount(wrapper);
        return count == null || count == 0L;
    }

    @Override
    public List<AppClassifyEntity> listByCode(String classifyCode) {
        return appClassifyMapper.selectByCode(classifyCode);
    }

    @Override
    public List<AppClassifyEntity> listByName(String classifyName) {
        return appClassifyMapper.selectByName(classifyName);
    }

    @Override
    public boolean checkCodeUniqueByLong(String classifyCode, Long excludeId) {
        if (!StringUtils.hasText(classifyCode)) {
            return true;
        }
        if (excludeId == null) {
            List<AppClassifyEntity> list = appClassifyMapper.selectByCode(classifyCode);
            return list.isEmpty();
        }
        List<AppClassifyEntity> list = appClassifyMapper.selectByCode(classifyCode);
        if (list.isEmpty()) {
            return true;
        }
        boolean hasOtherRecord = list.stream()
                .anyMatch(e -> !e.getId().equals(excludeId));
        return !hasOtherRecord;
    }

    @Override
    public boolean checkNameUniqueByLong(String classifyName, Long excludeId) {
        if (!StringUtils.hasText(classifyName)) {
            return true;
        }
        if (excludeId == null) {
            List<AppClassifyEntity> list = appClassifyMapper.selectByName(classifyName);
            return list.isEmpty();
        }
        List<AppClassifyEntity> list = appClassifyMapper.selectByName(classifyName);
        if (list.isEmpty()) {
            return true;
        }
        boolean hasOtherRecord = list.stream()
                .anyMatch(e -> !e.getId().equals(excludeId));
        return !hasOtherRecord;
    }
}
