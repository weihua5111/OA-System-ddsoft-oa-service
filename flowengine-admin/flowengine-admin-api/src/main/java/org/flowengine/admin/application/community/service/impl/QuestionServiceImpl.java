package org.flowengine.admin.application.community.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.satoken.utils.LoginHelper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.service.IQuestionService;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.application.community.vo.QuestionVO;
import org.flowengine.admin.domain.model.community.entity.*;
import org.flowengine.admin.domain.model.community.repository.*;
import org.flowengine.admin.infrastructure.community.mapper.QuestionMapper;
import org.flowengine.admin.infrastructure.community.mapper.AnswerMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 问题管理服务实现类
 *
 * @author 陈伟华
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionServiceImpl implements IQuestionService {

    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final QuestionLikeRepository questionLikeRepository;
    private final QuestionCollectRepository questionCollectRepository;
    private final QuestionMapper questionMapper;
    private final AnswerMapper answerMapper;
    private final SysUserMapper sysUserMapper;
    private final org.flowengine.admin.application.community.service.IPointsService pointsService;

    @Override
    public IPage<QuestionVO> listPage(QuestionQueryDTO dto, Long userId) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Page<QuestionVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<QuestionVO> result = questionMapper.selectQuestionPage(page, dto);
        
        if (userId != null && result.getRecords() != null) {
            for (QuestionVO vo : result.getRecords()) {
                vo.setIsLiked(checkIsLiked(vo.getId(), userId));
                vo.setIsCollected(checkIsCollected(vo.getId(), userId));
            }
        }
        return result;
    }

    @Override
    public QuestionVO getDetail(Long id, Long userId) {
        var question = questionRepository.findById(id)
            .orElseThrow(() -> new ServiceException("问题不存在"));
        
        QuestionVO vo = convertToQuestionVO(question);
        vo.setIsLiked(userId != null && checkIsLiked(id, userId));
        vo.setIsCollected(userId != null && checkIsCollected(id, userId));
        
        // 增加浏览次数
        question.setViewCount(question.getViewCount() + 1);
        question.setUpdateTime(LocalDateTime.now());
        questionRepository.updateById(question);
        
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long ask(QuestionCreateDTO dto) {
        Long userId = LoginHelper.getUserId();
        SysUserEntity user = sysUserMapper.selectCommunityProfileById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        QuestionEntity question = new QuestionEntity();
        question.setTitle(dto.getTitle());
        question.setContent(dto.getContent());
        question.setCategory(dto.getCategory());
        if (dto.getTags() != null && !dto.getTags().isEmpty()) {
            question.setTags(String.join(",", dto.getTags()));
        }
        question.setRewardPoints(dto.getRewardPoints() != null ? dto.getRewardPoints() : 0);
        question.setUserId(userId);
        question.setUserName(user.getUserName());
        question.setUserAvatar(user.getAvatar());
        question.setStatus(QuestionEntity.STATUS_OPEN);
        question.setViewCount(0);
        question.setAnswerCount(0);
        question.setLikeCount(0);
        question.setCollectCount(0);
        question.setHasAccepted(QuestionEntity.HAS_ACCEPTED_NO);
        question.setTopFlag(QuestionEntity.TOP_FLAG_NO);
        question.setEliteFlag(QuestionEntity.ELITE_FLAG_NO);
        question.setAuditStatus(QuestionEntity.AUDIT_STATUS_PASS);
        question.setCreateTime(LocalDateTime.now());
        question.setUpdateTime(LocalDateTime.now());
        question.setDelFlag("0");
        question.setTenantCode("default");

        questionRepository.save(question);

        // 有悬赏则冻结积分（在 question 已生成 ID 后，确保流水能带上 questionId）
        if (question.getRewardPoints() != null && question.getRewardPoints() > 0) {
            pointsService.freezeReward(userId, question.getId(), question.getRewardPoints());
        }

        return question.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(Long id, QuestionUpdateDTO dto) {
        var question = questionRepository.findById(id)
            .orElseThrow(() -> new ServiceException("问题不存在"));
        
        Long userId = LoginHelper.getUserId();
        if (!question.getUserId().equals(userId)) {
            throw new ServiceException("无权限修改他人问题");
        }

        question.setTitle(dto.getTitle());
        question.setContent(dto.getContent());
        question.setCategory(dto.getCategory());
        if (dto.getTags() != null) {
            question.setTags(String.join(",", dto.getTags()));
        }
        question.setUpdateTime(LocalDateTime.now());
        
        return questionRepository.updateById(question);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        var question = questionRepository.findById(id)
            .orElseThrow(() -> new ServiceException("问题不存在"));

        Long userId = LoginHelper.getUserId();
        if (!question.getUserId().equals(userId)) {
            throw new ServiceException("无权限删除他人问题");
        }

        // 如果有悬赏且未采纳，撤回时退回冻结积分
        boolean needRefund = question.getRewardPoints() != null
                && question.getRewardPoints() > 0
                && !QuestionEntity.HAS_ACCEPTED_YES.equals(question.getHasAccepted());

        boolean removed = questionRepository.deleteById(id);

        if (removed && needRefund) {
            pointsService.refundReward(userId, id, question.getRewardPoints());
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long answer(Long questionId, AnswerCreateDTO dto) {
        var question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ServiceException("问题不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        AnswerEntity answer = new AnswerEntity();
        answer.setQuestionId(questionId);
        answer.setContent(dto.getContent());
        answer.setUserId(userId);
        answer.setUserName(user.getUserName());
        answer.setUserAvatar(user.getAvatar());
        answer.setLikeCount(0);
        answer.setCommentCount(0);
        answer.setIsAccepted(AnswerEntity.IS_ACCEPTED_NO);
        answer.setCreateTime(LocalDateTime.now());
        answer.setUpdateTime(LocalDateTime.now());
        answer.setDelFlag("0");
        answer.setTenantCode("default");
        
        answerRepository.save(answer);

        // 更新问题的回答数量
        question.setAnswerCount(question.getAnswerCount() + 1);
        question.setUpdateTime(LocalDateTime.now());
        questionRepository.updateById(question);

        return answer.getId();
    }

    @Override
    public IPage<AnswerVO> getAnswerList(Long questionId, int pageNo, int pageSize) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Page<AnswerVO> page = new Page<>(pageNo, pageSize);
        return answerMapper.selectAnswerPage(page, questionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean acceptAnswer(Long questionId, Long answerId) {
        var question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ServiceException("问题不存在"));

        Long userId = LoginHelper.getUserId();
        if (!question.getUserId().equals(userId)) {
            throw new ServiceException("无权限采纳他人回答");
        }

        // 先确认回答存在且确实属于当前问题，避免跨问题采纳回答。
        var answer = answerRepository.findById(answerId)
            .orElseThrow(() -> new ServiceException("回答不存在"));
        if (!questionId.equals(answer.get().getQuestionId())) {
            throw new ServiceException("回答不属于当前问题");
        }

        // 采纳新回答（Repository会自动取消之前的采纳）
        answerRepository.acceptAnswer(answerId);

        // 更新问题的采纳状态
        question.setStatus(QuestionEntity.STATUS_CLOSED);
        question.setHasAccepted(QuestionEntity.HAS_ACCEPTED_YES);
        question.setUpdateTime(LocalDateTime.now());
        questionRepository.updateById(question);

        // 悬赏积分结算：把冻结中的积分转给答主（自答自赏时直接退回）
        if (question.getRewardPoints() != null && question.getRewardPoints() > 0) {
            pointsService.settleReward(question.getUserId(), answer.getUserId(),
                    questionId, question.getRewardPoints());
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean like(Long questionId) {
        var question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ServiceException("问题不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经点赞
        var existingLike = questionLikeRepository.findByQuestionIdAndUserId(questionId, userId);
        if (existingLike.isPresent()) {
            throw new ServiceException("已经点过赞了");
        }

        // 创建点赞记录
        SysUserEntity user = sysUserMapper.selectById(userId);
        QuestionLikeEntity like = new QuestionLikeEntity();
        like.setQuestionId(questionId);
        like.setUserId(userId);
        like.setUserName(user != null ? user.getUserName() : "");
        like.setCreateTime(LocalDateTime.now());
        like.setDelFlag("0");
        like.setTenantCode("default");
        questionLikeRepository.save(like);

        // 更新问题的点赞数
        question.setLikeCount(question.getLikeCount() + 1);
        question.setUpdateTime(LocalDateTime.now());
        questionRepository.updateById(question);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlike(Long questionId) {
        var question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ServiceException("问题不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经点赞
        var existingLike = questionLikeRepository.findByQuestionIdAndUserId(questionId, userId);
        if (existingLike.isEmpty()) {
            throw new ServiceException("尚未点赞");
        }

        // 删除点赞记录
        questionLikeRepository.deleteByQuestionIdAndUserId(questionId, userId);

        // 更新问题的点赞数
        question.setLikeCount(Math.max(0, question.getLikeCount() - 1));
        question.setUpdateTime(LocalDateTime.now());
        questionRepository.updateById(question);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean collect(Long questionId) {
        var question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ServiceException("问题不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经收藏
        var existingCollect = questionCollectRepository.findByQuestionIdAndUserId(questionId, userId);
        if (existingCollect.isPresent()) {
            throw new ServiceException("已经收藏过了");
        }

        // 创建收藏记录
        SysUserEntity user = sysUserMapper.selectById(userId);
        QuestionCollectEntity collect = new QuestionCollectEntity();
        collect.setQuestionId(questionId);
        collect.setUserId(userId);
        collect.setUserName(user != null ? user.getUserName() : "");
        collect.setCreateTime(LocalDateTime.now());
        collect.setDelFlag("0");
        collect.setTenantCode("default");
        questionCollectRepository.save(collect);

        // 更新问题的收藏数
        question.setCollectCount(question.getCollectCount() + 1);
        question.setUpdateTime(LocalDateTime.now());
        questionRepository.updateById(question);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean uncollect(Long questionId) {
        var question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ServiceException("问题不存在"));

        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已经收藏
        var existingCollect = questionCollectRepository.findByQuestionIdAndUserId(questionId, userId);
        if (existingCollect.isEmpty()) {
            throw new ServiceException("尚未收藏");
        }

        // 删除收藏记录
        questionCollectRepository.deleteByQuestionIdAndUserId(questionId, userId);

        // 更新问题的收藏数
        question.setCollectCount(Math.max(0, question.getCollectCount() - 1));
        question.setUpdateTime(LocalDateTime.now());
        questionRepository.updateById(question);

        return true;
    }

    @Override
    public IPage<QuestionVO> getMyQuestions(QuestionQueryDTO dto) {
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        Long userId = StpUtil.getLoginIdAsLong();
        Page<QuestionVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<QuestionVO> result = questionMapper.selectMyQuestionPage(page, userId, dto);
        
        if (result.getRecords() != null) {
            for (QuestionVO vo : result.getRecords()) {
                vo.setIsLiked(checkIsLiked(vo.getId(), userId));
                vo.setIsCollected(checkIsCollected(vo.getId(), userId));
            }
        }
        return result;
    }

    private QuestionVO convertToQuestionVO(QuestionEntity question) {
        QuestionVO vo = new QuestionVO();
        vo.setId(question.getId());
        vo.setQuestionTitle(question.getTitle());
        vo.setContent(question.getContent());
        vo.setCategory(question.getCategory());
        if (question.getTags() != null && !question.getTags().isEmpty()) {
            vo.setTagList(Arrays.asList(question.getTags().split(",")));
        }
        vo.setUserId(question.getUserId());
        vo.setUserName(question.getUserName());
        vo.setUserAvatar(question.getUserAvatar());
        vo.setStatus(question.getStatus());
        vo.setViewCount(question.getViewCount());
        vo.setAnswerCount(question.getAnswerCount());
        vo.setLikeCount(question.getLikeCount());
        vo.setCollectCount(question.getCollectCount());
        vo.setRewardPoints(question.getRewardPoints() != null ? question.getRewardPoints() : 0);
        vo.setHasAccepted(question.getHasAccepted());
        vo.setTopFlag(question.getTopFlag());
        vo.setEliteFlag(question.getEliteFlag());
        vo.setAuditStatus(question.getAuditStatus());
        vo.setCreateTime(question.getCreateTime());
        vo.setUpdateTime(question.getUpdateTime());
        return vo;
    }

    private boolean checkIsLiked(Long questionId, Long userId) {
        return questionLikeRepository.existsByQuestionIdAndUserId(questionId, userId);
    }

    private boolean checkIsCollected(Long questionId, Long userId) {
        return questionCollectRepository.existsByQuestionIdAndUserId(questionId, userId);
    }
}
