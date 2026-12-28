package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppAdminClassifyService;
import org.flowengine.admin.application.dto.AppAdminClassifySaveDTO;
import org.flowengine.admin.application.vo.AppAdminClassifyTreeVO;
import org.flowengine.admin.domain.model.business.entity.AppAdminClassifyEntity;
import org.flowengine.admin.infrastructure.business.mapper.AppAdminClassifyMapper;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * /app-admin 独立应用分类服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppAdminClassifyServiceImpl implements AppAdminClassifyService {

    private final AppAdminClassifyMapper mapper;

    private static final AtomicLong CODE_SEQ = new AtomicLong(0);

    @Override
    public List<AppAdminClassifyEntity> list() {
        LambdaQueryWrapper<AppAdminClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(AppAdminClassifyEntity::getSort)
               .orderByAsc(AppAdminClassifyEntity::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<AppAdminClassifyTreeVO> getTree() {
        return buildTree(toTreeNodes(list()), null);
    }

    private List<AppAdminClassifyTreeVO> toTreeNodes(List<AppAdminClassifyEntity> source) {
        List<AppAdminClassifyTreeVO> nodes = new ArrayList<>(source.size());
        for (AppAdminClassifyEntity entity : source) {
            AppAdminClassifyTreeVO vo = new AppAdminClassifyTreeVO();
            vo.setId(entity.getId());
            vo.setParentId(entity.getParentId());
            vo.setGroupName(entity.getGroupName());
            vo.setClassifyName(entity.getGroupName());
            vo.setClassifyCode(entity.getClassifyCode());
            vo.setIcon(entity.getIcon());
            vo.setSort(entity.getSort());
            vo.setIsShow(entity.getIsShow());
            vo.setShowInApps(entity.getShowInApps());
            vo.setStatus(entity.getStatus());
            nodes.add(vo);
        }
        return nodes;
    }

    /** parentId 传 null 取一级；存量迁移数据里一级同时存在 0 和 NULL 两种写法 */
    private List<AppAdminClassifyTreeVO> buildTree(List<AppAdminClassifyTreeVO> all, Long parentId) {
        List<AppAdminClassifyTreeVO> tree = new ArrayList<>();
        for (AppAdminClassifyTreeVO node : all) {
            Long pid = node.getParentId();
            boolean matched = parentId == null
                    ? (pid == null || pid == 0L)
                    : Objects.equals(pid, parentId);
            if (!matched) {
                continue;
            }
            node.setChildren(buildTree(all, node.getId()));
            tree.add(node);
        }
        return tree;
    }

    @Override
    public AppAdminClassifyEntity getById(Long id) {
        return id == null ? null : mapper.selectById(id);
    }

    @Override
    public List<AppAdminClassifyEntity> listByIds(List<Long> ids) {
        return ids == null || ids.isEmpty() ? List.of() : mapper.selectBatchIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(AppAdminClassifySaveDTO dto) {
        String nowUser = currentUsername();
        LocalDateTime now = LocalDateTime.now();
        AppAdminClassifyEntity entity = fillEntity(dto, nowUser, now);

        if (dto.getId() == null) {
            entity.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
            if (entity.getClassifyCode().isEmpty()) {
                entity.setClassifyCode("C" + System.currentTimeMillis() + CODE_SEQ.incrementAndGet());
            }
            entity.setCreateBy(nowUser);
            entity.setCreateTime(now);
            entity.setUpdateBy(nowUser);
            entity.setUpdateTime(now);
            mapper.insert(entity);
            return entity.getId();
        }

        // 迁移过来的存量记录一定存在；外部显式带 id 新建时也允许按该 id 落库，
        // 这样沿用旧分类 ID 的应用 appGroup 不会失效。
        if (mapper.selectById(dto.getId()) == null) {
            entity.setId(dto.getId());
            entity.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
            if (entity.getClassifyCode().isEmpty()) {
                entity.setClassifyCode("C" + System.currentTimeMillis() + CODE_SEQ.incrementAndGet());
            }
            entity.setCreateBy(nowUser);
            entity.setCreateTime(now);
            entity.setUpdateBy(nowUser);
            entity.setUpdateTime(now);
            mapper.insert(entity);
            return entity.getId();
        }

        // updateById 受全局 updateStrategy=NOT_NULL 约束，未传的字段保持原值；
        // 表单里所有字符串都已归一成空串，因此「清空图片/清空简介」能真正写回。
        // 分类编码例外：调用方没带回编码时置 null 让 MP 跳过，避免把原编码改掉。
        entity.setId(dto.getId());
        if (dto.getClassifyCode() == null || dto.getClassifyCode().isEmpty()) {
            entity.setClassifyCode(null);
        }
        entity.setUpdateBy(nowUser);
        entity.setUpdateTime(now);
        mapper.updateById(entity);
        return dto.getId();
    }

    private AppAdminClassifyEntity fillEntity(AppAdminClassifySaveDTO dto, String user, LocalDateTime now) {
        AppAdminClassifyEntity e = new AppAdminClassifyEntity();
        e.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        e.setParentIds(empty(dto.getParentIds()));
        e.setGroupName(empty(dto.getGroupName()));
        e.setTitle(empty(dto.getTitle()));
        e.setClassifyCode(empty(dto.getClassifyCode()));
        e.setSort(dto.getSort() == null ? 1 : dto.getSort());
        e.setIsShow(empty(dto.getIsShow()).isEmpty() ? "1" : dto.getIsShow());
        e.setShowInApps(empty(dto.getShowInApps()).isEmpty() ? "0" : dto.getShowInApps());
        e.setPcShow(empty(dto.getPcShow()).isEmpty() ? "1" : dto.getPcShow());
        e.setAppShow(empty(dto.getAppShow()).isEmpty() ? "1" : dto.getAppShow());
        e.setTopping(empty(dto.getTopping()).isEmpty() ? "0" : dto.getTopping());
        e.setListStyle(empty(dto.getListStyle()));
        e.setRange(empty(dto.getRange()));
        e.setBriefIntroduction(empty(dto.getBriefIntroduction()));
        e.setTitleColour(empty(dto.getTitleColour()));
        e.setBriefIntroductionColour(empty(dto.getBriefIntroductionColour()));
        e.setAgencyWork(empty(dto.getAgencyWork()));
        e.setWorkDone(empty(dto.getWorkDone()));
        e.setReserveOne(empty(dto.getReserveOne()));
        e.setReserveTwo(empty(dto.getReserveTwo()));
        e.setReserveTre(empty(dto.getReserveTre()));
        e.setIcon(empty(dto.getIcon()));
        e.setWebIcon(empty(dto.getWebIcon()));
        e.setBackgroundImage(empty(dto.getBackgroundImage()));
        e.setBackgroundColor(empty(dto.getBackgroundColor()));
        e.setShowImg(empty(dto.getShowImg()));
        e.setMenuCss(empty(dto.getMenuCss()));
        e.setNavigationCss(empty(dto.getNavigationCss()));
        e.setGroupParameter(empty(dto.getGroupParameter()));
        e.setType(empty(dto.getType()));
        e.setBusinessType(empty(dto.getBusinessType()));
        e.setStatus(dto.getStatus());
        e.setRemark(empty(dto.getRemark()));
        e.setUpdateBy(user);
        e.setUpdateTime(now);
        return e;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        assertNoChildren(List.of(id));
        return logicDelete(List.of(id)) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBatch(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        assertNoChildren(ids);
        return logicDelete(ids) > 0;
    }

    /**
     * 本实体没有继承 BaseEntity，全局自动填充器对这类实体的 updateFill
     * 只补 update_time、不补 update_by；而 sys_app_admin_classify.update_by 是 NOT NULL 列，
     * 直接调用 deleteById 做逻辑删除会生成 update_by = null 导致删除失败。
     * 这里改为显式带上 update_by/update_time 的逻辑删除，一条 SQL 完成。
     */
    private int logicDelete(List<Long> ids) {
        LambdaUpdateWrapper<AppAdminClassifyEntity> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(AppAdminClassifyEntity::getId, ids)
               .set(AppAdminClassifyEntity::getDelFlag, "1")
               .set(AppAdminClassifyEntity::getUpdateBy, currentUsername())
               .set(AppAdminClassifyEntity::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 只拦截「待删集合之外仍存在子分类」的情况，父子一起删时允许整棵子树删除 */
    private void assertNoChildren(List<Long> ids) {
        LambdaQueryWrapper<AppAdminClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(AppAdminClassifyEntity::getParentId, ids)
               .notIn(AppAdminClassifyEntity::getId, ids);
        long count = mapper.selectCount(wrapper);
        if (count > 0) {
            throw new RuntimeException("该分类下存在子分类，请先删除子分类");
        }
    }

    private static String empty(String value) {
        return value == null ? "" : value;
    }

    private static String currentUsername() {
        try {
            String username = LoginHelper.getUsername();
            return username == null ? "" : username;
        } catch (Exception e) {
            return "";
        }
    }
}
