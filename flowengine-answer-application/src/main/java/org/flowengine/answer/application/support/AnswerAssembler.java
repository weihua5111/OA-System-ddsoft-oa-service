package org.flowengine.answer.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.application.dto.AttachmentVO;
import org.flowengine.answer.application.dto.QuestionDetailVO;
import org.flowengine.answer.application.dto.QuestionVO;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.entity.QaQuestionTag;
import org.flowengine.answer.domain.entity.QaTag;
import org.flowengine.answer.domain.enums.TargetType;
import org.flowengine.answer.domain.repository.CategoryRepository;
import org.flowengine.answer.domain.repository.CollectRepository;
import org.flowengine.answer.domain.repository.LikeRepository;
import org.flowengine.answer.domain.repository.QuestionTagRepository;
import org.flowengine.answer.domain.repository.TagRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.core.service.UserService;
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
 * 问答 VO 组装器（Task 6）。
 * 20261126-chenweihua：用户姓名/分类名/标签/赞/藏全部批量查询后内存 Map 组装，禁 N+1——
 * 一页 10 条问题只打 6 次批量查询（users/categories/question_tag/tags/likes/collects），
 * 与行数无关。viewerId 为 null（未登录视角）时赞/藏标记恒 false，不打点赞收藏表。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerAssembler {

    private final UserService userService;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final QuestionTagRepository questionTagRepository;
    private final LikeRepository likeRepository;
    private final CollectRepository collectRepository;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 列表页批量组装：基础字段 + 姓名/分类/标签/赞/藏 */
    public List<QuestionVO> toVOList(List<QaQuestion> questions, Long viewerId) {
        List<QuestionVO> vos = new ArrayList<>(questions.size());
        for (QaQuestion q : questions) {
            vos.add(baseVO(q));
        }
        enrich(vos, questions, viewerId);
        return vos;
    }

    /** 详情页组装：单条走同一批量管线（1 条的批量），附件 JSON 串解析为 AttachmentVO 列表 */
    public QuestionDetailVO toDetailVO(QaQuestion q, Long viewerId) {
        QuestionDetailVO vo = new QuestionDetailVO();
        copyBase(q, vo);
        vo.setContent(q.getContent());
        vo.setAttachments(parseAttachments(q.getAttachments()));
        enrich(List.of(vo), List.of(q), viewerId);
        return vo;
    }

    /** 单个用户姓名（nickName 优先，userName 兜底）：close 退还流水等单点场景，单 id 不构成 N+1 */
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

    /** 附件 JSON 数组字符串→列表；空串/解析失败回空列表（详情可读性优先，不因脏数据 500） */
    public static List<AttachmentVO> parseAttachments(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<AttachmentVO> parsed = JsonUtils.parseArray(json, AttachmentVO.class);
            return parsed == null ? List.of() : parsed;
        } catch (RuntimeException e) {
            log.warn("[AnswerAssembler] 附件 JSON 解析失败，按空附件展示: {}", e.getMessage());
            return List.of();
        }
    }

    /** Long→String：VO 的 ID 一律 String 承载（write-numbers-as-strings 口径） */
    public static String idStr(Long id) {
        return id == null ? null : String.valueOf(id);
    }

    /** LocalDateTime→yyyy-MM-dd HH:mm:ss，null 安全 */
    public static String formatTime(LocalDateTime time) {
        return time == null ? null : TIME_FORMAT.format(time);
    }

    private static QuestionVO baseVO(QaQuestion q) {
        QuestionVO vo = new QuestionVO();
        copyBase(q, vo);
        return vo;
    }

    private static void copyBase(QaQuestion q, QuestionVO vo) {
        vo.setId(idStr(q.getId()));
        vo.setTitle(q.getTitle());
        vo.setCategoryId(idStr(q.getCategoryId()));
        vo.setAuthorId(idStr(q.getAuthorId()));
        vo.setStatus(q.getStatus());
        vo.setViewCount(intVal(q.getViewCount()));
        vo.setAnswerCount(intVal(q.getAnswerCount()));
        vo.setLikeCount(intVal(q.getLikeCount()));
        vo.setCollectCount(intVal(q.getCollectCount()));
        vo.setBountyPoints(intVal(q.getBountyPoints()));
        vo.setBountyStatus(q.getBountyStatus());
        vo.setBountyDeadline(formatTime(q.getBountyDeadline()));
        vo.setAcceptedAnswerId(idStr(q.getAcceptedAnswerId()));
        vo.setIsTop(q.getIsTop());
        vo.setTags(List.of());
        vo.setIsLiked(false);
        vo.setIsCollected(false);
        vo.setCreateTime(formatTime(q.getCreateTime()));
    }

    private static int intVal(Integer v) {
        return v == null ? 0 : v;
    }

    /**
     * 批量富化：vos 与 questions 按下标一一对应。
     * 六类查询各至多一次；空 id 集合短路，不打库。
     */
    private void enrich(List<? extends QuestionVO> vos, List<QaQuestion> questions, Long viewerId) {
        if (questions.isEmpty()) {
            return;
        }
        List<Long> questionIds = questions.stream().map(QaQuestion::getId).toList();
        Set<Long> authorIds = new LinkedHashSet<>();
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (QaQuestion q : questions) {
            if (q.getAuthorId() != null) {
                authorIds.add(q.getAuthorId());
            }
            if (q.getCategoryId() != null) {
                categoryIds.add(q.getCategoryId());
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
        Map<Long, String> categoryNames = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            for (QaCategory c : categoryRepository.selectByIds(new ArrayList<>(categoryIds))) {
                categoryNames.put(c.getId(), c.getName());
            }
        }

        List<QaQuestionTag> relations = questionTagRepository.selectByQuestionIds(questionIds);
        Set<Long> tagIds = new LinkedHashSet<>();
        for (QaQuestionTag rel : relations) {
            tagIds.add(rel.getTagId());
        }
        Map<Long, String> tagNames = new HashMap<>();
        if (!tagIds.isEmpty()) {
            for (QaTag t : tagRepository.selectByIds(new ArrayList<>(tagIds))) {
                tagNames.put(t.getId(), t.getName());
            }
        }
        Map<Long, List<String>> tagsByQuestion = new HashMap<>();
        for (QaQuestionTag rel : relations) {
            String name = tagNames.get(rel.getTagId());
            if (name != null) {
                tagsByQuestion.computeIfAbsent(rel.getQuestionId(), k -> new ArrayList<>()).add(name);
            }
        }

        Set<Long> liked = viewerId == null ? Set.of()
                : likeRepository.selectLikedTargetIds(viewerId, TargetType.QUESTION.getCode(), questionIds);
        Set<Long> collected = viewerId == null ? Set.of()
                : collectRepository.selectCollectedQuestionIds(viewerId, questionIds);

        for (int i = 0; i < vos.size(); i++) {
            QuestionVO vo = vos.get(i);
            QaQuestion q = questions.get(i);
            vo.setAuthorName(authorNames.get(q.getAuthorId()));
            vo.setCategoryName(categoryNames.get(q.getCategoryId()));
            vo.setTags(tagsByQuestion.getOrDefault(q.getId(), List.of()));
            vo.setIsLiked(liked.contains(q.getId()));
            vo.setIsCollected(collected.contains(q.getId()));
        }
    }
}
