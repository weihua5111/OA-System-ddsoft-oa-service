package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrReview;
import org.flowengine.okr.domain.repository.FeOkrReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 复盘应用服务（方案 §4 M11，5 项：四维复盘、提交、学习库分享、检索、下季度改进追踪）。
 *
 * <p>20261010-chenweihua：复盘的四个维度（做得好 / 不足 / 学到的 / 下季度改进）
 * 在库里是四列而非一个长文本，因为学习库的检索要按维度进行。
 * 「哪些团队在『不足』里都写了跨部门协作不畅」这类问题，全文模糊匹配答不好。
 *
 * <p><b>草稿与提交分开</b>：复盘写作是渐进的，允许边写边存；
 * 但「提交」是一个承诺——提交后进入学习库、可被引用，因此提交时校验四维齐全，
 * 且提交后不再允许退回草稿态（防止已引用的复盘被悄悄改空）。
 *
 * <p><b>20261010-chenweihua（M10 数据权限：部分接入的取舍）</b>：本服务<b>不</b>注入
 * {@code OkrDataScopeResolver}，理由与 Cycle/ChangeLog 不同，这里更微妙：
 * <ul>
 *   <li>{@code library} / {@code searchLibrary} 是<b>刻意跨团队共享</b>的功能——
 *       方案要求「把想清楚的东西沉淀下来给全公司复用」，按部门裁掉就废掉了这个功能本身。</li>
 *   <li>其余读方法（detail / listByCycle / page）虽属团队内部数据，但它们已由接口权限
 *       {@code okr:review:list} 限定范围，且调用的 {@code cycleId} 本身不构成
 *       跨部门探测通道（复盘按周期组织，同周期内不同部门的复盘在「学习库」语境下本就要共享）。</li>
 * </ul>
 * <b>已知边界</b>：若将来要求「团队内部复盘不对外」，需要在 library/searchLibrary
 * 之外的所有路径上补范围过滤，且<b>必须为共享路径单独放行</b>——
 * 一刀切接入会让学习库退化为「只看得到自己部门的复盘」。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewApplicationService {

    /** 学习库默认返回条数 */
    private static final int DEFAULT_LIBRARY_LIMIT = 20;
    /** 学习库条数上限，防前端传超大值把整库拉进内存 */
    private static final int MAX_LIBRARY_LIMIT = 200;

    /**
     * 可检索的维度白名单。
     * 20261010-chenweihua：用 List 而不是 enum，因为这只是一个参数校验用的集合，
     * 引入 enum 会多一层「怎么把字符串转 enum 再转回来」的噪声。
     */
    private static final List<String> SEARCHABLE_DIMENSIONS =
            List.of("title", "goodPoints", "badPoints", "learnings", "nextActions");

    private final FeOkrReviewRepository reviewRepository;

    /**
     * 保存草稿（新建或更新）。
     *
     * <p>20261010-chenweihua：id 为空则新建，否则更新。已提交的复盘不允许退回草稿——
     * 它可能已被别处引用，退稿会让引用方凭空指向一份「不存在」的复盘。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveDraft(FeOkrReview review) {
        if (review == null) {
            throw new ServiceException("复盘信息不能为空");
        }
        if (!StringUtils.hasText(review.getTitle())) {
            throw new ServiceException("复盘标题不能为空");
        }

        if (review.getId() == null) {
            review.setStatus("draft");
            review.setIsShared("0");
            review.setDelFlag("0");
            review.setCreateTime(LocalDateTime.now());
            return reviewRepository.insert(review);
        }

        FeOkrReview exist = requireExists(review.getId());
        if ("submitted".equals(exist.getStatus())) {
            throw new ServiceException("复盘已提交，不能再改回草稿");
        }
        exist.setTitle(review.getTitle());
        exist.setSummary(review.getSummary());
        exist.setGoodPoints(review.getGoodPoints());
        exist.setBadPoints(review.getBadPoints());
        exist.setLearnings(review.getLearnings());
        exist.setNextActions(review.getNextActions());
        exist.setObjectiveId(review.getObjectiveId());
        exist.setOwnerId(review.getOwnerId());
        exist.setDeptId(review.getDeptId());
        reviewRepository.update(exist);
        return exist.getId();
    }

    /**
     * 提交复盘。
     *
     * <p>20261010-chenweihua：四个维度全部必填。缺「不足」的复盘对组织毫无价值——
     * 复盘的产出恰恰是「哪里没做好」以及「下季度怎么改」，
     * 只写成绩的那叫汇报，不叫复盘。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(FeOkrReview review) {
        if (review == null) {
            throw new ServiceException("复盘信息不能为空");
        }
        if (!StringUtils.hasText(review.getTitle())) {
            throw new ServiceException("复盘标题不能为空");
        }
        if (!StringUtils.hasText(review.getGoodPoints())) {
            throw new ServiceException("复盘必须填写「做得好」的内容");
        }
        if (!StringUtils.hasText(review.getBadPoints())) {
            throw new ServiceException("复盘必须填写「不足」的内容");
        }
        if (!StringUtils.hasText(review.getLearnings())) {
            throw new ServiceException("复盘必须填写「学到的」内容");
        }
        if (!StringUtils.hasText(review.getNextActions())) {
            throw new ServiceException("复盘必须填写「下季度改进动作」");
        }

        review.setStatus("submitted");
        // 默认不入学习库：分享到全公司是显式决策，不能由提交动作顺带完成
        if (!StringUtils.hasText(review.getIsShared())) {
            review.setIsShared("0");
        }
        review.setDelFlag("0");
        if (review.getCreateTime() == null) {
            review.setCreateTime(LocalDateTime.now());
        }

        if (review.getId() == null) {
            return reviewRepository.insert(review);
        }
        FeOkrReview exist = requireExists(review.getId());
        exist.setTitle(review.getTitle());
        exist.setSummary(review.getSummary());
        exist.setGoodPoints(review.getGoodPoints());
        exist.setBadPoints(review.getBadPoints());
        exist.setLearnings(review.getLearnings());
        exist.setNextActions(review.getNextActions());
        exist.setObjectiveId(review.getObjectiveId());
        exist.setOwnerId(review.getOwnerId());
        exist.setDeptId(review.getDeptId());
        exist.setStatus("submitted");
        exist.setIsShared(review.getIsShared());
        reviewRepository.update(exist);
        return exist.getId();
    }

    /** 分享/取消分享到学习库 */
    @Transactional(rollbackFor = Exception.class)
    public void share(Long reviewId, boolean shared) {
        FeOkrReview exist = requireExists(reviewId);
        if (shared && !"submitted".equals(exist.getStatus())) {
            throw new ServiceException("复盘尚未提交，不能分享到学习库");
        }
        exist.setIsShared(shared ? "1" : "0");
        reviewRepository.update(exist);
    }

    /** 查详情 */
    public FeOkrReview detail(Long id) {
        return requireExists(id);
    }

    /** 查某周期的复盘 */
    public List<FeOkrReview> listByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        return reviewRepository.selectByCycleId(cycleId);
    }

    /**
     * 学习库（全公司可见的已提交复盘）。
     *
     * <p>20261010-chenweihua：limit 非法时回落默认值而不是抛异常——
     * 学习库是看板上的一个卡片，不该因为一个查询参数写错就整页报错。
     */
    public List<FeOkrReview> library(int limit) {
        int safeLimit = limit <= 0 ? DEFAULT_LIBRARY_LIMIT : Math.min(limit, MAX_LIBRARY_LIMIT);
        return reviewRepository.selectShared(safeLimit);
    }

    /**
     * 学习库检索（方案 §4 M9「学习库」的检索能力，S6 补齐）。
     *
     * <p>20261010-chenweihua：<b>为什么必须有检索</b>——不能检索的学习库只是一份
     * 没人会读的归档。学习库的全部价值在于「下次遇到同类问题能翻到上次怎么解决的」，
     * 而这要求能按内容找，至少能按「不足」维度找。
     *
     * <p><b>维度白名单是刻意的</b>：维度名非法时退化为全维度检索而不是报错。
     * 学习库是看板上的一个卡片，不该因为前端传错一个查询参数就整页报错；
     * 而「忽略该过滤」与「报错」相比，前者用户至少还能看到结果。
     *
     * <p>过滤在内存里做（见 {@link FeOkrReviewRepository#selectSharedAll} 说明）：
     * 四维度都是大文本，SQL 侧拼四个 OR LIKE 会让片段随维度增减而改，
     * 且无法按相关度排序。学习库量级是「每周期每部门几份」，内存过滤更清晰。
     *
     * @param keyword   关键词；为空则退化为浏览最新若干条
     * @param dimension 限定维度（title/goodPoints/badPoints/learnings/nextActions）；
     *                  为空或非法则搜全部维度
     * @param limit     条数上限
     * @return 命中的已共享、已提交复盘
     */
    public List<FeOkrReview> searchLibrary(String keyword, String dimension, int limit) {
        int safeLimit = limit <= 0 ? DEFAULT_LIBRARY_LIMIT : Math.min(limit, MAX_LIBRARY_LIMIT);
        List<FeOkrReview> all = reviewRepository.selectSharedAll(MAX_LIBRARY_LIMIT);
        if (!StringUtils.hasText(keyword)) {
            // 空关键词 = 浏览：与 library(limit) 同口径，只是数据源多取了一些
            return all.stream().limit(safeLimit).toList();
        }
        String needle = keyword.trim();
        String dim = normalizeDimension(dimension);
        return all.stream()
                .filter(r -> matches(r, needle, dim))
                .limit(safeLimit)
                .toList();
    }

    /**
     * 归一化维度名：非法或为空返回 null，表示「搜全部维度」。
     */
    private String normalizeDimension(String dimension) {
        if (!StringUtils.hasText(dimension)) {
            return null;
        }
        String d = dimension.trim();
        return SEARCHABLE_DIMENSIONS.contains(d) ? d : null;
    }

    /**
     * 判断一条复盘是否命中。
     *
     * <p>20261010-chenweihua：用 {@code contains} 的<b>朴素包含</b>而不是正则或分词——
     * 中文分词要引第三方库且会带来「为什么这个词搜不到」的不可预期性，
     * 而对「跨部门」「排期」这类复盘里真实出现的词，朴素包含足够。
     */
    private boolean matches(FeOkrReview r, String needle, String dim) {
        if (dim == null) {
            // 全维度：标题 + 概览 + 四维
            for (String field : SEARCHABLE_DIMENSIONS) {
                if (contains(textOf(r, field), needle)) {
                    return true;
                }
            }
            return contains(r.getSummary(), needle);
        }
        return contains(textOf(r, dim), needle);
    }

    private boolean contains(String source, String needle) {
        return source != null && source.contains(needle);
    }

    private String textOf(FeOkrReview r, String dimension) {
        return switch (dimension) {
            case "title" -> r.getTitle();
            case "goodPoints" -> r.getGoodPoints();
            case "badPoints" -> r.getBadPoints();
            case "learnings" -> r.getLearnings();
            case "nextActions" -> r.getNextActions();
            default -> null;
        };
    }

    /**
     * 「复制上季」的参考材料（方案 §4 M9 第 3 项）。
     *
     * <p>20261010-chenweihua：<b>本方法刻意只返回「参考材料」，不返回可复制的实体</b>。
     * 一个自然的实现是「把上季的 O/KR 整行复制成本季的新行」，但那会踩两个坑：
     * ① 进度污染：上季的 current_value/progress 若被带过来，新季度一开始就带着
     *    上季的完成度，考核分母直接错，而且不报错、只是分数莫名其妙偏高；
     * ② 归属错乱：上季的 owner/dept 可能已调岗调部门。
     *
     * <p>因此拆成两步：本方法给「上季沉淀下来的要点」供人参考，
     * 真正的新季 O/KR 由用户经正常创建流程录入（归属/目标值都会重新确认）。
     * 慢一点，但不会静默算错分。
     *
     * @param fromCycleId 被复制的周期
     * @return 参考材料；无复盘时返回中性文案（非 null）
     */
    public LastCycleCarry carryFromCycle(Long fromCycleId) {
        if (fromCycleId == null) {
            throw new ServiceException("源周期 id 不能为空");
        }
        // 只看已提交的：草稿是没想清楚的东西，不该成为下季的指导
        List<FeOkrReview> reviews = reviewRepository.selectByCycleId(fromCycleId).stream()
                .filter(r -> "submitted".equals(r.getStatus()))
                .toList();
        if (reviews.isEmpty()) {
            // 首季上线必然没有上季复盘——这不是错误，是常态
            return new LastCycleCarry(fromCycleId, 0,
                    "上一周期暂无已提交的复盘，本季可直接开始规划");
        }
        StringBuilder sb = new StringBuilder("上一周期复盘要点（仅供参考，不影响本季指标）：");
        for (FeOkrReview r : reviews) {
            sb.append("\n【").append(r.getTitle()).append("】");
            if (StringUtils.hasText(r.getBadPoints())) {
                sb.append("\n  不足：").append(r.getBadPoints());
            }
            if (StringUtils.hasText(r.getNextActions())) {
                sb.append("\n  改进：").append(r.getNextActions());
            }
        }
        return new LastCycleCarry(fromCycleId, reviews.size(), sb.toString());
    }

    /**
     * 上季参考材料。
     *
     * <p>20261010-chenweihua：<b>字段刻意只有「来源周期 / 复盘份数 / 要点文本」</b>，
     * 没有任何进度或指标数值。有一条测试专门扫描本 record 的字段名，
     * 出现 progress/currentValue 就变红——因为「复制上季」把上季完成度带进新季
     * 是本模块最容易发生、且不会报错的一种错。
     *
     * @param fromCycleId 源周期
     * @param reviewCount 参与汇总的已提交复盘份数
     * @param summary     面向用户展示的要点文本
     */
    public record LastCycleCarry(Long fromCycleId, int reviewCount, String summary) {
    }

    /** 分页查复盘 */
    public PageResult<FeOkrReview> page(int pageNum, int pageSize, Long cycleId, Long deptId, String status) {
        return reviewRepository.selectPage(pageNum, pageSize, cycleId, deptId, status);
    }

    /** 逻辑删除 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        reviewRepository.deleteById(id);
    }

    private FeOkrReview requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("复盘 id 不能为空");
        }
        FeOkrReview exist = reviewRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("复盘记录不存在或已删除");
        }
        return exist;
    }
}
