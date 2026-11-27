package org.flowengine.wiki.application.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.wiki.application.dto.ArticleDetailVO;
import org.flowengine.wiki.application.dto.ArticleVO;
import org.flowengine.wiki.domain.entity.WikiArticle;
import org.flowengine.wiki.domain.entity.WikiCategory;
import org.flowengine.wiki.domain.entity.WikiSpace;
import org.flowengine.wiki.domain.repository.CategoryRepository;
import org.flowengine.wiki.domain.repository.FavoriteRepository;
import org.flowengine.wiki.domain.repository.LikeRepository;
import org.flowengine.wiki.domain.repository.SpaceRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 文档 VO 组装器。
 * 20261127-chenweihua：作者名/空间名/目录名/点赞/收藏全部批量查询后内存 Map 组装，禁 N+1——
 * 一页 20 条只打 5 次批量查询，与行数无关。viewerId 为 null 时赞/藏标记恒 false，不查关系表。
 */
@Component
@RequiredArgsConstructor
public class ArticleAssembler {

    private final UserService userService;
    private final SpaceRepository spaceRepository;
    private final CategoryRepository categoryRepository;
    private final LikeRepository likeRepository;
    private final FavoriteRepository favoriteRepository;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 列表批量组装 */
    public List<ArticleVO> toVOList(List<WikiArticle> articles, Long viewerId, boolean isAdmin) {
        List<ArticleVO> vos = new ArrayList<>(articles.size());
        for (WikiArticle article : articles) {
            ArticleVO vo = new ArticleVO();
            copyBase(article, vo);
            vos.add(vo);
        }
        enrich(vos, articles, viewerId, isAdmin);
        return vos;
    }

    /** 详情组装：单条走同一批量管线（1 条的批量），额外带正文 */
    public ArticleDetailVO toDetail(WikiArticle article, Long viewerId, boolean isAdmin) {
        ArticleDetailVO vo = new ArticleDetailVO();
        copyBase(article, vo);
        vo.setContent(article.getContent());
        enrich(List.of(vo), List.of(article), viewerId, isAdmin);
        return vo;
    }

    /** 单个用户姓名（nickName 优先，userName 兜底）；单 id 不构成 N+1 */
    public String userName(Long userId) {
        if (userId == null) {
            return "";
        }
        List<UserDTO> users = userService.selectListByIds(List.of(userId));
        if (users == null || users.isEmpty()) {
            return "";
        }
        UserDTO u = users.get(0);
        return StringUtils.hasText(u.getNickName()) ? u.getNickName() : u.getUserName();
    }

    /** 批量用户姓名（版本列表用）：一次查询，避免逐条 userName 打 N 次库 */
    public Map<Long, String> userNames(List<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return names;
        }
        List<UserDTO> users = userService.selectListByIds(userIds);
        if (users != null) {
            for (UserDTO u : users) {
                names.put(u.getUserId(), StringUtils.hasText(u.getNickName()) ? u.getNickName() : u.getUserName());
            }
        }
        return names;
    }

    /** Long→String：雪花 ID 一律字符串承载，防前端 Number 精度丢失 */
    public static String idStr(Long id) {
        return id == null ? null : String.valueOf(id);
    }

    /** LocalDateTime→yyyy-MM-dd HH:mm:ss，null 安全 */
    public static String formatTime(LocalDateTime time) {
        return time == null ? null : TIME_FORMAT.format(time);
    }

    /** 标签 JSON 数组串→列表；脏数据按空标签展示，不因历史脏数据 500 */
    public static List<String> parseTags(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<String> parsed = JsonUtils.parseArray(json, String.class);
            return parsed == null ? List.of() : parsed;
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    private static void copyBase(WikiArticle article, ArticleVO vo) {
        vo.setId(idStr(article.getId()));
        vo.setSpaceId(idStr(article.getSpaceId()));
        vo.setCategoryId(idStr(article.getCategoryId()));
        vo.setTitle(article.getTitle());
        vo.setSummary(article.getSummary());
        vo.setTags(parseTags(article.getTags()));
        vo.setStatus(article.getStatus());
        vo.setTopFlag(article.getTopFlag());
        vo.setEssenceFlag(article.getEssenceFlag());
        vo.setVersion(article.getVersion() == null ? 1 : article.getVersion());
        vo.setReadCount(intVal(article.getReadCount()));
        vo.setLikeCount(intVal(article.getLikeCount()));
        vo.setFavoriteCount(intVal(article.getFavoriteCount()));
        vo.setAuthorId(idStr(article.getAuthorId()));
        vo.setPublishTime(formatTime(article.getPublishTime()));
        vo.setCreateTime(formatTime(article.getCreateTime()));
        vo.setIsLiked(false);
        vo.setIsFavorited(false);
        vo.setCanEdit(false);
    }

    private static int intVal(Integer v) {
        return v == null ? 0 : v;
    }

    /** 批量富化：vos 与 articles 按下标一一对应，各类查询至多一次 */
    private void enrich(List<? extends ArticleVO> vos, List<WikiArticle> articles,
                        Long viewerId, boolean isAdmin) {
        if (articles.isEmpty()) {
            return;
        }
        List<Long> articleIds = articles.stream().map(WikiArticle::getId).toList();
        Set<Long> authorIds = new LinkedHashSet<>();
        Set<Long> spaceIds = new LinkedHashSet<>();
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (WikiArticle a : articles) {
            if (a.getAuthorId() != null) {
                authorIds.add(a.getAuthorId());
            }
            if (a.getSpaceId() != null) {
                spaceIds.add(a.getSpaceId());
            }
            if (a.getCategoryId() != null) {
                categoryIds.add(a.getCategoryId());
            }
        }

        Map<Long, String> authorNames = new HashMap<>();
        if (!authorIds.isEmpty()) {
            List<UserDTO> users = userService.selectListByIds(new ArrayList<>(authorIds));
            if (users != null) {
                for (UserDTO u : users) {
                    authorNames.put(u.getUserId(),
                            StringUtils.hasText(u.getNickName()) ? u.getNickName() : u.getUserName());
                }
            }
        }
        Map<Long, String> spaceNames = new HashMap<>();
        for (Long spaceId : spaceIds) {
            WikiSpace space = spaceRepository.selectById(spaceId);
            if (space != null) {
                spaceNames.put(spaceId, space.getName());
            }
        }
        Map<Long, String> categoryNames = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            for (WikiCategory c : categoryRepository.selectByIds(new ArrayList<>(categoryIds))) {
                categoryNames.put(c.getId(), c.getName());
            }
        }

        Set<Long> liked = viewerId == null ? Set.of()
                : likeRepository.selectLikedArticleIds(viewerId, articleIds);
        Set<Long> favorited = viewerId == null ? Set.of()
                : favoriteRepository.selectFavoritedArticleIds(viewerId, articleIds);

        for (int i = 0; i < vos.size(); i++) {
            ArticleVO vo = vos.get(i);
            WikiArticle article = articles.get(i);
            vo.setAuthorName(authorNames.get(article.getAuthorId()));
            vo.setSpaceName(spaceNames.get(article.getSpaceId()));
            vo.setCategoryName(categoryNames.get(article.getCategoryId()));
            vo.setIsLiked(liked.contains(article.getId()));
            vo.setIsFavorited(favorited.contains(article.getId()));
            vo.setCanEdit(isAdmin || (viewerId != null && viewerId.equals(article.getAuthorId())));
        }
    }
}
