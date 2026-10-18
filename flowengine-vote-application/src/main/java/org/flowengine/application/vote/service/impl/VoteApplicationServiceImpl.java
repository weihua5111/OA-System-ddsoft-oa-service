package org.flowengine.application.vote.service.impl;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.vote.dto.*;
import org.flowengine.application.vote.service.VoteApplicationService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.domain.model.vote.aggregate.Vote;
import org.flowengine.domain.model.vote.aggregate.VoteOption;
import org.flowengine.domain.model.vote.aggregate.VoteUserAnswer;
import org.flowengine.domain.repository.vote.VoteOptionRepository;
import org.flowengine.domain.repository.vote.VoteRepository;
import org.flowengine.domain.repository.vote.VoteUserAnswerRepository;
import org.flowengine.domain.repository.vote.VoteUserAuthRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 投票应用服务实现
 * <p>
 * R4 整改（2026-09-04）：移除对 infrastructure 层的 4 个 Mapper 与 4 个 PO 的直接依赖，
 * 改用 domain 层的 4 个 Repository 端口。
 * <ul>
 *   <li>VoteRepository → 投票聚合根 CRUD + 分页 + 状态更新</li>
 *   <li>VoteOptionRepository → 投票选项 CRUD</li>
 *   <li>VoteUserAnswerRepository → 用户投票答案</li>
 *   <li>VoteUserAuthRepository → 投票授权用户关系</li>
 * </ul>
 * <p>
 * 迁移自 jeespring-community/vote/VoteService.java
 *
 * @author 陈伟华
 * @date 2026-04-17
 * @modified 2026-09-04 陈伟华 R4 反向依赖整改：移除 VoteMapper/VoteOptionMapper/VoteUserAnswerMapper/VoteUserPOMapper 注入，改用 4 个 Repository 端口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VoteApplicationServiceImpl implements VoteApplicationService {

    private final VoteRepository voteRepository;
    private final VoteOptionRepository voteOptionRepository;
    private final VoteUserAnswerRepository voteUserAnswerRepository;
    private final VoteUserAuthRepository voteUserAuthRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveVote(VoteSaveDTO dto, Long userId, String userName) {
        Vote vote = new Vote();
        boolean isNew = (dto.getId() == null);

        if (isNew) {
            vote.setTitle(dto.getTitle());
            vote.setExplain(dto.getExplain());
            vote.setState(1); // 未发布
            vote.setStartTime(dto.getStartTime());
            vote.setEndTime(dto.getEndTime());
            vote.setAuthAllUser(dto.getAuthAllUser() != null ? dto.getAuthAllUser() : 1);
            vote.setEverydayMaxNum(dto.getEverydayMaxNum());
            vote.setCreateUser(String.valueOf(userId));
            vote.setShowContent(dto.getShowContent());
            vote.setActivityId(dto.getActivityId());
            vote.setBackgroundPhoto(dto.getBackgroundPhoto());
            vote.setTenantId(1L);
            vote.setCreateBy(userName);
            vote.setCreateTime(LocalDateTime.now());
            vote.setUpdateBy(userName);
            vote.setUpdateTime(LocalDateTime.now());
            vote.setDelFlag("0");
            Long newId = voteRepository.insert(vote);
            log.info("新增投票: id={}, title={}", newId, dto.getTitle());
        } else {
            // 归属校验：仅发起人本人或管理员可更新他人投票（R2-G 高危 IDOR）
            Vote existing = voteRepository.selectById(dto.getId()).orElse(null);
            if (existing == null) {
                throw new VoteException("投票不存在");
            }
            if (!isOwnerOrAdmin(existing.getCreateUser(), userId)) {
                throw new VoteException("无权修改他人投票");
            }
            vote.setId(dto.getId());
            vote.setTitle(dto.getTitle());
            vote.setExplain(dto.getExplain());
            vote.setStartTime(dto.getStartTime());
            vote.setEndTime(dto.getEndTime());
            vote.setAuthAllUser(dto.getAuthAllUser());
            vote.setEverydayMaxNum(dto.getEverydayMaxNum());
            vote.setShowContent(dto.getShowContent());
            vote.setActivityId(dto.getActivityId());
            vote.setBackgroundPhoto(dto.getBackgroundPhoto());
            vote.setUpdateBy(userName);
            vote.setUpdateTime(LocalDateTime.now());
            voteRepository.updateById(vote);

            // 删除原有的用户权限，重新添加
            voteUserAuthRepository.deleteAllVoteUser(dto.getId());
            log.info("更新投票: id={}, title={}", dto.getId(), dto.getTitle());
        }

        // 保存投票选项
        for (VoteOptionDTO optionDTO : dto.getVoteList()) {
            VoteOption option = new VoteOption();
            option.setParentId(vote.getId());
            option.setContentTitle(optionDTO.getContentTitle());
            option.setChoiceType(optionDTO.getChoiceType());
            option.setMinChoiceNum(optionDTO.getMinChoiceNum() != null ? optionDTO.getMinChoiceNum() : 1);
            option.setMaxChoiceNum(optionDTO.getMaxChoiceNum() != null ? optionDTO.getMaxChoiceNum() : 1);
            option.setTenantId(1L);
            option.setCreateBy(userName);
            option.setCreateTime(LocalDateTime.now());
            option.setDelFlag("0");

            // 将选项列表转换为字符串
            if (optionDTO.getContent() != null && !optionDTO.getContent().isEmpty()) {
                option.setContentStr(String.join("___", optionDTO.getContent()));
            }

            if (optionDTO.getId() == null) {
                voteOptionRepository.insert(option);
            } else {
                option.setId(optionDTO.getId());
                voteOptionRepository.updateById(option);
            }
        }

        // 保存投票用户权限
        if (dto.getAuthAllUser() != null && dto.getAuthAllUser() == 0 && dto.getAuthUserIds() != null) {
            for (Long authUserId : dto.getAuthUserIds()) {
                voteUserAuthRepository.addVoteUser(vote.getId(), authUserId);
            }
        }

        return vote.getId();
    }

    @Override
    public VoteVO getVoteForEdit(Long id, Long userId) {
        Optional<Vote> voteOpt = voteRepository.selectById(id);
        if (voteOpt.isEmpty()) {
            return null;
        }
        Vote vote = voteOpt.get();
        // 归属/授权校验：仅发起人、编辑授权人或管理员可读取编辑态（含受限授权名单）
        if (!isOwnerOrAdmin(vote.getCreateUser(), userId)
                && voteUserAuthRepository.isUserAuthEdit(id, userId) == 0) {
            throw new VoteException("无权查看该投票");
        }
        return buildVoteDetail(vote, true);
    }

    @Override
    public VoteVO getVoteForPreview(Long id, Long userId) {
        Optional<Vote> voteOpt = voteRepository.selectById(id);
        if (voteOpt.isEmpty()) {
            return null;
        }
        // 预览仅返回公开字段，不下发受限授权用户名单
        return buildVoteDetail(voteOpt.get(), false);
    }

    /**
     * 组装投票详情 VO；includeAuthList=false 时不返回授权用户名单（预览态）
     */
    private VoteVO buildVoteDetail(Vote vote, boolean includeAuthList) {
        VoteVO vo = convertToVO(vote);

        // 查询选项
        List<VoteOption> options = voteOptionRepository.selectByParentId(vote.getId());
        List<VoteOptionVO> optionVOList = options.stream().map(this::convertToOptionVO).collect(Collectors.toList());
        vo.setVoteList(optionVOList);

        // 查询权限用户（仅编辑态、受限投票才下发）
        if (includeAuthList && vote.getAuthAllUser() != null && vote.getAuthAllUser() == 0) {
            List<AuthUserVO> authUserVOList = voteUserAuthRepository.getAuthUserList(vote.getId()).stream()
                    .map(au -> {
                        AuthUserVO authVO = new AuthUserVO();
                        authVO.setId(au.getId());
                        authVO.setName(au.getName());
                        return authVO;
                    })
                    .collect(Collectors.toList());
            vo.setAuthUserList(authUserVOList);
        }

        return vo;
    }

    /**
     * 判断当前用户是否为投票发起人或超级管理员
     */
    private boolean isOwnerOrAdmin(String createUser, Long userId) {
        if (userId != null && LoginHelper.isAdmin()) {
            return true;
        }
        return createUser != null && userId != null && createUser.equals(String.valueOf(userId));
    }

    @Override
    public Map<String, Object> queryVotePage(VoteQueryDTO query) {
        PageResult<Vote> pageResult = voteRepository.selectPage(
                query.getPageNo(), query.getPageSize(),
                query.getTitle(), query.getState(), query.getCreateUser());

        List<VoteVO> records = pageResult.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", pageResult.getTotal());
        result.put("pageNo", pageResult.getCurrent());
        result.put("pageSize", pageResult.getSize());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteVote(Long id, Long userId) {
        Vote vote = voteRepository.selectById(id).orElse(null);
        if (vote == null) {
            return false;
        }
        // 归属校验：仅发起人本人或管理员可删除（R2-G 高危 IDOR）
        if (!isOwnerOrAdmin(vote.getCreateUser(), userId)) {
            return false;
        }
        doDeleteVote(id);
        return true;
    }

    /**
     * 内部删除（批量删除等系统上下文使用，不做归属校验）
     */
    private void doDeleteVote(Long id) {
        voteRepository.deleteById(id);
        voteUserAuthRepository.deleteAllVoteUser(id);
        voteOptionRepository.deleteByParentId(id);
        log.info("删除投票: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateVoteState(Long id, Integer state, Long userId) {
        Vote vote = voteRepository.selectById(id).orElse(null);
        if (vote == null) {
            return false;
        }
        // 20261018-QA(23)：原仅查 isUserAuthEdit、未含 owner/admin。公开投票（authAllUser=1，
        // sys_vote_user 无行）下发起人/管理员反而被阻断，而授权名单用户可改他人投票状态（IDOR 残留）。
        // 对齐同文件 deleteVote(:231) 与 CommunityService.updateVoteState 的既有模式：
        // 仅发起人本人或管理员可发布/开始/结束投票。
        if (!isOwnerOrAdmin(vote.getCreateUser(), userId)) {
            return false;
        }
        voteRepository.updateVoteState(id, state);
        log.info("更新投票状态: id={}, state={}", id, state);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveUserVote(Long voteId, String optionIds, String results, Long userId) {
        // 检查投票是否在有效时间内
        if (!isVoteInTime(voteId)) {
            throw new VoteException("投票不在有效时间内");
        }

        // 检查用户权限
        if (!checkUserVoteAuth(voteId, userId)) {
            throw new VoteException("没有投票权限");
        }

        // 检查是否已投票
        if (hasUserVoted(voteId, userId)) {
            throw new VoteException("已投过票，不能重复投票");
        }

        String[] idArr = optionIds.split(",");
        String[] resultArr = results.split("-");

        for (int i = 0; i < idArr.length; i++) {
            Long optionId = Long.parseLong(idArr[i]);
            String answer = resultArr[i];
            voteUserAnswerRepository.saveUserVoteResult(optionId, userId, answer);
        }

        log.info("用户投票: voteId={}, userId={}", voteId, userId);
        return true;
    }

    @Override
    public VoteSummaryVO getVoteSummary(Long voteId, Long userId) {
        Vote vote = voteRepository.selectById(voteId).orElse(null);
        // 归属校验：仅发起人或管理员可查看汇总（R2-G 低危）
        if (vote != null && !isOwnerOrAdmin(vote.getCreateUser(), userId)) {
            throw new VoteException("无权查看该投票汇总");
        }
        return buildSummary(voteId);
    }

    /**
     * 组装投票汇总（无归属校验，供本人查看自己作答等内部场景使用）
     */
    private VoteSummaryVO buildSummary(Long voteId) {
        Vote vote = voteRepository.selectById(voteId).orElse(null);
        VoteSummaryVO summary = new VoteSummaryVO();
        if (vote != null) {
            summary.setTitle(vote.getTitle());
            summary.setExplain(vote.getExplain());
        }

        List<VoteOption> options = voteOptionRepository.selectByParentId(voteId);
        List<VoteCountVO> countList = new ArrayList<>();

        int totalUserNum = 0;
        String lastSubmitTime = null;

        for (VoteOption option : options) {
            VoteCountVO countVO = new VoteCountVO();
            int userNum = voteUserAnswerRepository.countDistinctUser(option.getId());
            countVO.setTotalVoteNum(userNum);
            countList.add(countVO);
            totalUserNum += userNum;

            // 获取最后的提交时间
            List<VoteUserAnswer> answers = voteUserAnswerRepository.selectByParentId(option.getId());
            if (!answers.isEmpty()) {
                lastSubmitTime = answers.get(answers.size() - 1).getCreateTime()
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            }
        }

        summary.setVoteNums(countList);
        summary.setSubmitUserNum(totalUserNum);
        summary.setLastSubmitTime(lastSubmitTime);

        summary.setMaxUserNum(voteUserAuthRepository.getAuthUserList(voteId).size());

        return summary;
    }

    @Override
    public VoteSummaryVO getUserVoteSummary(Long voteId, Long userId) {
        VoteSummaryVO summary = buildSummary(voteId);

        // 获取用户投票答案
        List<String> answers = voteUserAuthRepository.getVoteAnswerList(voteId, userId);
        if (!answers.isEmpty()) {
            summary.setLastSubmitTime(answers.get(0));
        }

        return summary;
    }

    @Override
    public boolean isVoteInTime(Long voteId) {
        Optional<Vote> voteOpt = voteRepository.selectById(voteId);
        if (voteOpt.isEmpty()) {
            return false;
        }
        Vote vote = voteOpt.get();

        LocalDateTime now = LocalDateTime.now();

        // 更新已开始的投票状态
        if (vote.getState() != null && vote.getState() == 2 && vote.getStartTime() != null && !now.isBefore(vote.getStartTime())) {
            voteRepository.updateVoteState(voteId, 3); // 已开始
            vote.setState(3);
        }

        // 检查状态是否为已开始
        if (vote.getState() == null || vote.getState() != 3) {
            return false;
        }

        // 检查结束时间
        if (vote.getEndTime() != null && now.isAfter(vote.getEndTime())) {
            voteRepository.updateVoteState(voteId, 4); // 已结束
            return false;
        }

        return true;
    }

    @Override
    public boolean checkUserVoteAuth(Long voteId, Long userId) {
        int count = voteUserAuthRepository.isUserAuthVote(voteId, userId);
        return count > 0;
    }

    @Override
    public boolean hasUserVoted(Long voteId, Long userId) {
        int count = voteUserAuthRepository.findUserVoteState(userId, voteId);
        return count > 0;
    }

    @Override
    public HomeTotalVO getHomeTotal(Long userId) {
        HomeTotalVO total = new HomeTotalVO();

        // 统计我发起的
        long myCreateCount = voteRepository.countByCreateUser(String.valueOf(userId));

        // 统计我要参与的（未投票）—— 已开始的投票
        long notSubmitCount = voteRepository.countByState(3);

        // 统计我已经参与的 —— 已结束的投票
        long submitCount = voteRepository.countByState(4);

        total.setMyCreate((int) myCreateCount);
        total.setNotSubmit((int) notSubmitCount);
        total.setSubmitComplete((int) submitCount);

        return total;
    }

    @Override
    public Map<String, Object> getMyCreateVotePage(VoteQueryDTO query, Long userId) {
        PageResult<Vote> pageResult = voteRepository.selectMyCreateVote(
                query.getPageNo(), query.getPageSize(), String.valueOf(userId));

        List<VoteVO> records = pageResult.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", pageResult.getTotal());
        result.put("pageNo", pageResult.getCurrent());
        result.put("pageSize", pageResult.getSize());
        return result;
    }

    @Override
    public Map<String, Object> getMyParticipateVotePage(VoteQueryDTO query, Long userId, String submitState) {
        PageResult<Vote> pageResult = voteRepository.selectMyParticipateVote(
                query.getPageNo(), query.getPageSize(), userId, submitState);

        List<VoteVO> records = pageResult.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", pageResult.getTotal());
        result.put("pageNo", pageResult.getCurrent());
        result.put("pageSize", pageResult.getSize());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAllStartVote() {
        voteRepository.updateAllStartVote();
        voteRepository.updateAllEndVote();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchDeleteVote(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return false;
        }
        for (Long id : ids) {
            doDeleteVote(id);
        }
        return true;
    }

    private VoteVO convertToVO(Vote vote) {
        VoteVO vo = new VoteVO();
        vo.setId(vote.getId());
        vo.setTitle(vote.getTitle());
        vo.setExplain(vote.getExplain());
        vo.setState(vote.getState());
        vo.setStartTime(vote.getStartTime());
        vo.setEndTime(vote.getEndTime());
        vo.setAuthAllUser(vote.getAuthAllUser());
        vo.setEverydayMaxNum(vote.getEverydayMaxNum());
        vo.setCreateUser(vote.getCreateUser());
        vo.setShowContent(vote.getShowContent());
        vo.setActivityId(vote.getActivityId());
        vo.setBackgroundPhoto(vote.getBackgroundPhoto());
        vo.setCreateTime(vote.getCreateTime());
        vo.setUpdateTime(vote.getUpdateTime());

        // 设置状态名称
        if (vote.getState() != null) {
            switch (vote.getState()) {
                case 1 -> vo.setStateName("未发布");
                case 2 -> vo.setStateName("已发布");
                case 3 -> vo.setStateName("已开始");
                case 4 -> vo.setStateName("已结束");
                default -> vo.setStateName("未知");
            }
        }

        return vo;
    }

    private VoteOptionVO convertToOptionVO(VoteOption option) {
        VoteOptionVO vo = new VoteOptionVO();
        vo.setId(option.getId());
        vo.setParentId(option.getParentId());
        vo.setContentTitle(option.getContentTitle());
        vo.setChoiceType(option.getChoiceType());
        vo.setMinChoiceNum(option.getMinChoiceNum());
        vo.setMaxChoiceNum(option.getMaxChoiceNum());
        // 解析选项内容
        if (StrUtil.isNotBlank(option.getContentStr())) {
            vo.setContent(Arrays.asList(option.getContentStr().split("___")));
        }
        return vo;
    }

    /**
     * 投票业务异常
     */
    public static class VoteException extends RuntimeException {
        public VoteException(String message) {
            super(message);
        }
    }
}