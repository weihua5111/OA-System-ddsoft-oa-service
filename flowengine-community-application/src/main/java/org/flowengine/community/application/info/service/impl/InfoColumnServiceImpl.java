package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.dto.InfoClassVO;
import org.flowengine.community.application.info.dto.InfoColumnVO;
import org.flowengine.community.application.info.service.InfoColumnService;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoClassMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoColumnMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoClassPO;
import org.flowengine.community.infrastructure.info.persistence.InfoColumnPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 信息栏目/分类服务实现
 * <p>
 * 栏目（info_column）> 分类（info_class）两级结构，文章挂在分类下、分类挂在栏目下。
 * 栏目分类均支持自定义排序与展示样式（背景/标题样式对齐旧系统）。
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

    @Override
    @Transactional(readOnly = true)
    public List<InfoColumnVO> listColumns() {
        // 栏目按 sort 升序
        List<InfoColumnPO> columns = columnMapper.selectList(
            new LambdaQueryWrapper<InfoColumnPO>().orderByAsc(InfoColumnPO::getSort));
        // 分类按 sort 升序一次性查出后按栏目分组
        List<InfoClassPO> classes = classMapper.selectList(
            new LambdaQueryWrapper<InfoClassPO>().orderByAsc(InfoClassPO::getSort));
        Map<String, List<InfoClassPO>> classByColumn = classes.stream()
            .collect(Collectors.groupingBy(c -> StrUtil.blankToDefault(c.getColumnId(), "")));

        return columns.stream().map(column -> {
            InfoColumnVO vo = new InfoColumnVO();
            vo.setId(column.getId());
            vo.setModuleId(column.getModuleId());
            vo.setName(column.getName());
            vo.setSort(column.getSort());
            vo.setDescription(column.getDescription());
            vo.setLogo(column.getLogo());
            vo.setTitle(column.getTitle());
            vo.setBackgroundType(column.getBackgroundType());
            vo.setBackgroundColor(column.getBackgroundColor());
            vo.setBackgroundImage(column.getBackgroundImage());
            vo.setUserList(column.getUserList());
            // 挂载分类列表
            vo.setClassList(classByColumn.getOrDefault(String.valueOf(column.getId()), List.of())
                .stream().map(this::toClassVO).collect(Collectors.toList()));
            return vo;
        }).collect(Collectors.toList());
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