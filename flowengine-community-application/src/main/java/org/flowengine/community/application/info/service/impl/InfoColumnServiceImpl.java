package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.JsonUtils;
import org.flowengine.community.application.info.dto.InfoClassVO;
import org.flowengine.community.application.info.dto.InfoColumnVO;
import org.flowengine.community.application.info.service.InfoColumnService;
import org.flowengine.community.infrastructure.info.mapper.InfoAppClassifyMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoClassMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoColumnMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoSystemConfigMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoClassPO;
import org.flowengine.community.infrastructure.info.persistence.InfoColumnPO;
import org.flowengine.community.infrastructure.info.persistence.InfoSystemConfigPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 信息栏目/分类服务实现
 * <p>
 * 依赖 / 被依赖 / 约束：
 * 依赖：信息系统配置 publish_config（发布栏目口径）、sys_app_classify（栏目节点实时名称）、
 * 遗留 info_column / info_class（仅供历史栏目维护接口读写，不再是发布与展示的数据源）。
 * 被依赖：InfoHomeController（门户栏目树）、InfoColumnController（栏目/分类维护接口）、
 * InfoArticleServiceImpl（统计按栏目分布）。
 * 约束：门户与发布可选栏目一律取 publish_config，配置为空即空树，不回退遗留表；
 * 两级结构 = 栏目（columnId）> 子栏目/分类（subIds），文章挂在两者上。
 *
 * @author flowengine
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InfoColumnServiceImpl implements InfoColumnService {

    private final InfoColumnMapper columnMapper;
    private final InfoClassMapper classMapper;
    private final InfoArticleMapper articleMapper;
    private final InfoSystemConfigMapper systemConfigMapper;
    private final InfoAppClassifyMapper appClassifyMapper;

    /** 信息系统配置键：发布栏目配置（栏目口径的唯一数据源） */
    private static final String PUBLISH_CONFIG_KEY = "publish_config";

    /**
     * 栏目树（口径收口后唯一数据源：信息系统配置【新建文章栏目配置】）。
     * <p>遗留 info_column / info_class 早已不是发布栏目来源，继续 JOIN 它会让门户导航
     * 显示一堆配置里根本没勾的栏目，且改名后名称不同步；现在按配置里的应用分类节点 id
     * 一次批量回查 sys_app_classify 的实时名称，配置未勾选或节点已删除的都不出树。
     * 排序沿用配置数组顺序（管理员在配置页里的勾选顺序即是展示顺序），
     * 背景/Logo 等样式字段本树不提供，消费方（门户左侧导航）只用 id/name/classList。</p>
     */
    @Override
    @Transactional(readOnly = true)
    public List<InfoColumnVO> listColumns() {
        List<Dict> config = readPublishConfig();
        if (config.isEmpty()) {
            return List.of();
        }
        // 栏目 + 子栏目一次查完：配置里存的是 id 快照，名称必须以应用分类实时值为准
        Map<String, String> nameById = lookupClassifyNames(config);
        List<InfoColumnVO> tree = new ArrayList<>();
        int columnSort = 0;
        for (Dict item : config) {
            String columnId = item.getStr("columnId");
            String columnName = nameById.get(columnId);
            if (columnName == null) {
                continue;
            }
            InfoColumnVO vo = new InfoColumnVO();
            vo.setId(toLong(columnId));
            vo.setName(columnName);
            vo.setSort(columnSort++);
            vo.setClassList(toClassList(item, columnId, nameById));
            tree.add(vo);
        }
        return tree;
    }

    /** 配置项里的子栏目（subIds 顺序即展示顺序，名称同样取应用分类实时值） */
    private List<InfoClassVO> toClassList(Dict item, String columnId, Map<String, String> nameById) {
        // Dict 只有 <T> getBean(String)，没有带 Class 参数的重载；靠赋值目标推断类型
        List<Object> subIds = item.getBean("subIds");
        if (CollUtil.isEmpty(subIds)) {
            return List.of();
        }
        List<InfoClassVO> list = new ArrayList<>();
        int sort = 0;
        for (Object rawSubId : subIds) {
            if (rawSubId == null) {
                continue;
            }
            String subId = String.valueOf(rawSubId);
            String name = nameById.get(subId);
            if (name == null) {
                continue;
            }
            InfoClassVO classVO = new InfoClassVO();
            classVO.setId(toLong(subId));
            classVO.setColumnId(toLong(columnId));
            classVO.setName(name);
            classVO.setSort(sort++);
            list.add(classVO);
        }
        return list;
    }

    /** 发布栏目配置（JSON 数组：[{columnId, columnName, subIds}]），未配置或解析失败时返回空列表 */
    private List<Dict> readPublishConfig() {
        List<InfoSystemConfigPO> configs = systemConfigMapper.selectList(
            new LambdaQueryWrapper<InfoSystemConfigPO>()
                .eq(InfoSystemConfigPO::getConfigKey, PUBLISH_CONFIG_KEY));
        if (configs.isEmpty()) {
            return List.of();
        }
        String configValue = configs.get(0).getConfigValue();
        if (StrUtil.isBlank(configValue)) {
            return List.of();
        }
        try {
            List<Dict> columns = JsonUtils.parseArrayMap(configValue);
            return columns != null ? columns : List.of();
        } catch (Exception e) {
            log.warn("[Info] 发布栏目配置解析失败, configValue={}", configValue, e);
            return List.of();
        }
    }

    /** 批量回查配置里全部节点（栏目 + 子栏目）的应用分类实时名称，键为配置里的 id 原样字符串 */
    private Map<String, String> lookupClassifyNames(List<Dict> config) {
        List<Long> ids = new ArrayList<>();
        for (Dict item : config) {
            addId(ids, item.get("columnId"));
            List<Object> subIds = item.getBean("subIds");
            if (CollUtil.isNotEmpty(subIds)) {
                subIds.forEach(subId -> addId(ids, subId));
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<String, String> nameById = new HashMap<>();
        try {
            for (Map<String, Object> row : appClassifyMapper.selectNamesByIds(ids)) {
                Object id = row.get("id");
                Object name = row.get("name");
                if (id != null && name != null) {
                    nameById.put(String.valueOf(id), String.valueOf(name));
                }
            }
        } catch (Exception e) {
            log.warn("[Info] 栏目配置的应用分类名称回查失败, ids={}", ids, e);
        }
        return nameById;
    }

    /** 配置里的 id 可能是字符串也可能是数字，统一转 Long；非数字的历史脏值跳过 */
    private static void addId(List<Long> ids, Object rawId) {
        Long id = toLong(rawId == null ? null : String.valueOf(rawId));
        if (id != null && !ids.contains(id)) {
            ids.add(id);
        }
    }

    /** 字符串 id -> Long（空白与非数字返回 null） */
    private static Long toLong(String rawId) {
        if (StrUtil.isBlank(rawId)) {
            return null;
        }
        try {
            return Long.valueOf(rawId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveColumn(InfoColumnPO po) {
        if (StrUtil.isBlank(po.getName())) {
            throw new ServiceException("栏目名称不能为空");
        }
        if (po.getId() == null) {
            po.setId(IdUtil.getSnowflakeNextId());
            if (po.getSort() == null) {
                po.setSort(0);
            }
            fillCreate(po);
        }
        fillUpdate(po);
        columnMapper.insertOrUpdate(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteColumn(Long id) {
        // 存在分类或文章时禁止删除，防止数据悬挂
        Long classCount = classMapper.selectCount(
            new LambdaQueryWrapper<InfoClassPO>().eq(InfoClassPO::getColumnId, String.valueOf(id)));
        if (classCount != null && classCount > 0) {
            throw new ServiceException("栏目下存在分类，无法删除");
        }
        Long articleCount = articleMapper.selectCount(
            new LambdaQueryWrapper<org.flowengine.community.infrastructure.info.persistence.InfoArticlePO>()
                .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticlePO::getColumnId, String.valueOf(id)));
        if (articleCount != null && articleCount > 0) {
            throw new ServiceException("栏目下存在文章，无法删除");
        }
        columnMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveClass(InfoClassPO po) {
        if (StrUtil.isBlank(po.getName())) {
            throw new ServiceException("分类名称不能为空");
        }
        if (po.getId() == null) {
            po.setId(IdUtil.getSnowflakeNextId());
            if (po.getSort() == null) {
                po.setSort(0);
            }
            fillCreate(po);
        }
        fillUpdate(po);
        classMapper.insertOrUpdate(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteClass(Long id) {
        // 分类下存在文章时禁止删除
        Long articleCount = articleMapper.selectCount(
            new LambdaQueryWrapper<org.flowengine.community.infrastructure.info.persistence.InfoArticlePO>()
                .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticlePO::getClassId, String.valueOf(id)));
        if (articleCount != null && articleCount > 0) {
            throw new ServiceException("分类下存在文章，无法删除");
        }
        classMapper.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfoClassVO> listClassOptions() {
        return classMapper.selectList(
                new LambdaQueryWrapper<InfoClassPO>().orderByAsc(InfoClassPO::getSort))
            .stream().map(this::toClassVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> badgeCounts(String currentUserId) {
        // 运营角标：待审文章数（管理端红点）
        Long pending = articleMapper.selectCount(
            new LambdaQueryWrapper<org.flowengine.community.infrastructure.info.persistence.InfoArticlePO>()
                .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticlePO::getAuditStatus, "0"));
        Map<String, Object> result = new HashMap<>(2);
        result.put("pendingArticle", pending == null ? 0 : pending);
        return result;
    }

    // ==================== 私有辅助方法 ====================

    /** PO -> 分类展示VO */
    private InfoClassVO toClassVO(InfoClassPO c) {
        InfoClassVO vo = new InfoClassVO();
        vo.setId(c.getId());
        vo.setColumnId(c.getColumnId() == null ? null : Long.valueOf(c.getColumnId()));
        vo.setModuleId(c.getModuleId());
        vo.setName(c.getName());
        vo.setSort(c.getSort());
        vo.setDescription(c.getDescription());
        vo.setLogo(c.getLogo());
        vo.setTitle(c.getTitle());
        vo.setBackgroundType(c.getBackgroundType());
        vo.setBackgroundColor(c.getBackgroundColor());
        vo.setBackgroundImage(c.getBackgroundImage());
        vo.setUserList(c.getUserList());
        return vo;
    }

    private void fillCreate(InfoColumnPO po) {
        LocalDateTime now = LocalDateTime.now();
        po.setCreateBy(null);
        po.setCreateTime(now);
        po.setUpdateTime(now);
        po.setDelFlag("0");
    }

    private void fillCreate(InfoClassPO po) {
        LocalDateTime now = LocalDateTime.now();
        po.setCreateBy(null);
        po.setCreateTime(now);
        po.setUpdateTime(now);
        po.setDelFlag("0");
    }

    private void fillUpdate(InfoColumnPO po) {
        po.setUpdateTime(LocalDateTime.now());
    }

    private void fillUpdate(InfoClassPO po) {
        po.setUpdateTime(LocalDateTime.now());
    }
}