package org.flowengine.wiki.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.wiki.application.dto.SpaceCmd;
import org.flowengine.wiki.application.dto.SpaceVO;
import org.flowengine.wiki.domain.entity.WikiSpace;
import org.flowengine.wiki.domain.repository.ArticleRepository;
import org.flowengine.wiki.domain.repository.CategoryRepository;
import org.flowengine.wiki.domain.repository.SpaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 空间应用服务。
 * 20261127-chenweihua：只注入仓储端口，不出现 Mapper；校验用 if + ServiceException（规范 §5.5）；
 * 事务注解只放 public 写方法。空间删除前必须空（无目录、无文档），否则文档会失去归属。
 */
@Service
@RequiredArgsConstructor
public class SpaceApplicationService {

    private final SpaceRepository spaceRepository;
    private final CategoryRepository categoryRepository;
    private final ArticleRepository articleRepository;

    private static final int NAME_MAX = 50;
    private static final int DESC_MAX = 500;
    private static final String ENABLED = "0";
    private static final String DISABLED = "1";
    private static final String NOT_DELETED = "0";

    /** 空间列表：前台只给启用空间；管理端给全量。文档数一次聚合查回，禁 N+1 */
    public List<SpaceVO> list(boolean includeDisabled) {
        List<WikiSpace> spaces = includeDisabled ? spaceRepository.selectAll() : spaceRepository.selectEnabled();
        Map<Long, Long> counts = articleRepository.countPublishedBySpaceIds(
                spaces.stream().map(WikiSpace::getId).toList());
        return spaces.stream().map(space -> toVO(space, counts.getOrDefault(space.getId(), 0L))).toList();
    }

    public SpaceVO detail(Long id) {
        WikiSpace space = requireSpace(id);
        Map<Long, Long> counts = articleRepository.countPublishedBySpaceIds(List.of(space.getId()));
        return toVO(space, counts.getOrDefault(space.getId(), 0L));
    }

    /** 供文档服务复用：空间必须存在且启用 */
    public WikiSpace requireEnabled(Long id) {
        WikiSpace space = requireSpace(id);
        space.assertWritable();
        return space;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(SpaceCmd cmd, Long userId) {
        if (cmd == null) {
            throw new ServiceException("空间信息不能为空");
        }
        String name = validateName(cmd.getName());
        if (spaceRepository.existsByName(name, null)) {
            throw new ServiceException("空间名称已存在");
        }
        LocalDateTime now = LocalDateTime.now();
        WikiSpace space = new WikiSpace();
        space.setName(name);
        space.setDescription(descriptionOrEmpty(cmd.getDescription()));
        space.setIcon(cmd.getIcon() == null ? "" : cmd.getIcon().trim());
        space.setSort(cmd.getSort() == null ? 0 : cmd.getSort());
        space.setStatus(ENABLED);
        space.setDelFlag(NOT_DELETED);
        space.setCreateBy(userId);
        space.setCreateTime(now);
        spaceRepository.insert(space);
        return space.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SpaceCmd cmd, Long userId) {
        if (cmd == null) {
            throw new ServiceException("空间信息不能为空");
        }
        WikiSpace space = requireSpace(id);
        String name = validateName(cmd.getName());
        if (spaceRepository.existsByName(name, id)) {
            throw new ServiceException("空间名称已存在");
        }
        String status = StringUtils.hasText(cmd.getStatus()) ? cmd.getStatus().trim() : space.getStatus();
        if (!ENABLED.equals(status) && !DISABLED.equals(status)) {
            throw new ServiceException("空间状态不正确");
        }
        space.setName(name);
        space.setDescription(descriptionOrEmpty(cmd.getDescription()));
        space.setIcon(cmd.getIcon() == null ? "" : cmd.getIcon().trim());
        space.setSort(cmd.getSort() == null ? 0 : cmd.getSort());
        space.setStatus(status);
        space.setUpdateBy(userId);
        spaceRepository.update(space);
    }

    /**
     * 删除空间：必须为空空间。
     * 【为什么不允许级联删】文档是知识资产，误删空间会连带整棵目录树与全部文档；
     * 强制先清空，把「不可逆」变成一个需要多步确认的动作。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireSpace(id);
        if (categoryRepository.countBySpaceId(id) > 0) {
            throw new ServiceException("空间下还有目录，请先删除目录");
        }
        if (articleRepository.countBySpaceId(id) > 0) {
            throw new ServiceException("空间下还有文档，无法删除");
        }
        spaceRepository.softDeleteById(id);
    }

    private WikiSpace requireSpace(Long id) {
        if (id == null) {
            throw new ServiceException("空间ID不能为空");
        }
        WikiSpace space = spaceRepository.selectById(id);
        if (space == null) {
            throw new ServiceException("空间不存在或已删除");
        }
        return space;
    }

    private static String validateName(String name) {
        if (!StringUtils.hasText(name)) {
            throw new ServiceException("空间名称不能为空");
        }
        String trimmed = name.trim();
        if (trimmed.length() > NAME_MAX) {
            throw new ServiceException("空间名称不能超过" + NAME_MAX + "字");
        }
        return trimmed;
    }

    private static String descriptionOrEmpty(String description) {
        if (!StringUtils.hasText(description)) {
            return "";
        }
        String trimmed = description.trim();
        if (trimmed.length() > DESC_MAX) {
            throw new ServiceException("空间说明不能超过" + DESC_MAX + "字");
        }
        return trimmed;
    }

    private static SpaceVO toVO(WikiSpace space, long articleCount) {
        SpaceVO vo = new SpaceVO();
        vo.setId(String.valueOf(space.getId()));
        vo.setName(space.getName());
        vo.setDescription(space.getDescription());
        vo.setIcon(space.getIcon());
        vo.setSort(space.getSort());
        vo.setStatus(space.getStatus());
        vo.setArticleCount(articleCount);
        return vo;
    }
}
