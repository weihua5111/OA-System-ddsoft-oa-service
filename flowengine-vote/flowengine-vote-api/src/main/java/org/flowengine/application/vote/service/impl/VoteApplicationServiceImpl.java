package org.flowengine.application.vote.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.vote.dto.*;
import org.flowengine.application.vote.service.VoteApplicationService;
import org.flowengine.infrastructure.vote.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260417-投票应用服务实现
 * 迁移自 jeespring-community/vote/VoteService.java
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VoteApplicationServiceImpl implements VoteApplicationService {

    private final VoteMapper voteMapper;
    private final VoteOptionMapper optionMapper;
    private final VoteUserAnswerMapper answerMapper;
    private final VoteUserPOMapper voteUserMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveVote(VoteSaveDTO dto, Long userId, String userName) {
        VotePO po = new VotePO();
        boolean isNew = (dto.getId() == null);

        if (isNew) {
            po.setTitle(dto.getTitle());
            po.setExplain(dto.getExplain());
            po.setState(1); // 未发布
            po.setStartTime(dto.getStartTime());
            po.setEndTime(dto.getEndTime());
            po.setAuthAllUser(dto.getAuthAllUser() != null ? dto.getAuthAllUser() : 1);
            po.setEverydayMaxNum(dto.getEverydayMaxNum());
            po.setCreateUser(String.valueOf(userId));
            po.setShowContent(dto.getShowContent());
            po.setActivityId(dto.getActivityId());
            po.setBackgroundPhoto(dto.getBackgroundPhoto());
            po.setTenantId(1L);
            po.setCreateBy(userName);
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateBy(userName);
            po.setUpdateTime(LocalDateTime.now());
            po.setDelFlag(0);
            voteMapper.insert(po);
            log.info("新增投票: id={}, title={}", po.getId(), dto.getTitle());
        } else {
            po.setId(dto.getId());
            po.setTitle(dto.getTitle());
            po.setExplain(dto.getExplain());
            po.setStartTime(dto.getStartTime());
            po.setEndTime(dto.getEndTime());
            po.setAuthAllUser(dto.getAuthAllUser());
            po.setEverydayMaxNum(dto.getEverydayMaxNum());
            po.setShowContent(dto.getShowContent());
            po.setActivityId(dto.getActivityId());
            po.setBackgroundPhoto(dto.getBackgroundPhoto());
            po.setUpdateBy(userName);
            po.setUpdateTime(LocalDateTime.now());
            voteMapper.updateById(po);

            // 删除原有的用户权限，重新添加
            voteMapper.deleteAllVoteUser(dto.getId());
            log.info("更新投票: id={}, title={}", dto.getId(), dto.getTitle());
        }

        // 保存投票选项
        for (VoteOptionDTO optionDTO : dto.getVoteList()) {
            VoteOptionPO optionPO = new VoteOptionPO();
            optionPO.setParentId(po.getId());
            optionPO.setContentTitle(optionDTO.getContentTitle());
            optionPO.setChoiceType(optionDTO.getChoiceType());
            optionPO.setMinChoiceNum(optionDTO.getMinChoiceNum() != null ? optionDTO.getMinChoiceNum() : 1);
            optionPO.setMaxChoiceNum(optionDTO.getMaxChoiceNum() != null ? optionDTO.getMaxChoiceNum() : 1);
            optionPO.setTenantId(1L);
            optionPO.setCreateBy(userName);
            optionPO.setCreateTime(LocalDateTime.now());
            optionPO.setDelFlag(0);

            // 将选项列表转换为字符串
            if (optionDTO.getContent() != null && !optionDTO.getContent().isEmpty()) {
                optionPO.setContentStr(String.join("___", optionDTO.getContent()));
            }

            if (optionDTO.getId() == null) {
                optionMapper.insert(optionPO);
            } else {
                optionPO.setId(optionDTO.getId());
                optionMapper.updateById(optionPO);
            }
        }

        // 保存投票用户权限
        if (dto.getAuthAllUser() != null && dto.getAuthAllUser() == 0 && dto.getAuthUserIds() != null) {
            for (Long authUserId : dto.getAuthUserIds()) {
                voteMapper.addVoteUser(po.getId(), authUserId);
            }
        }

        return po.getId();
    }

    @Override
    public VoteVO getVoteForEdit(Long id) {
        VotePO po = voteMapper.selectById(id);
        if (po == null) {
            return null;
        }

        VoteVO vo = convertToVO(po);

        // 查询选项
        List<VoteOptionPO> options = optionMapper.selectByParentId(id);
        List<VoteOptionVO> optionVOList = options.stream().map(optPO -> {
            VoteOptionVO optVO = new VoteOptionVO();
            optVO.setId(optPO.getId());
            optVO.setParentId(optPO.getParentId());
            optVO.setContentTitle(optPO.getContentTitle());
            optVO.setChoiceType(optPO.getChoiceType());
            optVO.setMinChoiceNum(optPO.getMinChoiceNum());
            optVO.setMaxChoiceNum(optPO.getMaxChoiceNum());
            // 解析选项内容
            if (StrUtil.isNotBlank(optPO.getContentStr())) {
                optVO.setContent(Arrays.asList(optPO.getContentStr().split("___")));
            }
            return optVO;
        }).collect(Collectors.toList());
        vo.setVoteList(optionVOList);

        // 查询权限用户
        if (po.getAuthAllUser() != null && po.getAuthAllUser() == 0) {
            List<Map<String, Object>> authUsers = voteMapper.getAuthUserList(id);
            List<AuthUserVO> authUserVOList = authUsers.stream().map(map -> {
                AuthUserVO authVO = new AuthUserVO();
                authVO.setId(Long.valueOf(String.valueOf(map.get("id"))));
                authVO.setName((String) map.get("name"));
                return authVO;
            }).collect(Collectors.toList());
            vo.setAuthUserList(authUserVOList);
        }

        return vo;
    }

    @Override
    public VoteVO getVoteForPreview(Long id) {
        return getVoteForEdit(id);
    }

    @Override
    public Map<String, Object> queryVotePage(VoteQueryDTO query) {
        Page<VotePO> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<VotePO> pageResult = voteMapper.selectVotePage(page, query.getTitle(), query.getState(), query.getCreateUser());

        List<VoteVO> records = pageResult.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", pageResult.getTotal());
        result.put("pageNo", pageResult.getCurrent());
        result.put("pageSize", pageResult.getSize());
        result.put("pages", pageResult.getPages());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteVote(Long id) {
        voteMapper.deleteById(id);
        voteMapper.deleteAllVoteUser(id);
        optionMapper.deleteByParentId(id);
        log.info("删除投票: id={}", id);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateVoteState(Long id, Integer state, Long userId) {
        // 检查权限
        int hasAuth = voteMapper.isUserAuthEdit(id, userId);
        if (hasAuth == 0) {
            return false;
        }
        voteMapper.updateVoteState(id, state);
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
            voteMapper.saveUserVoteResult(optionId, userId, answer);
        }

        log.info("用户投票: voteId={}, userId={}", voteId, userId);
        return true;
    }

    @Override
    public VoteSummaryVO getVoteSummary(Long voteId) {
        VotePO vote = voteMapper.selectById(voteId);
        VoteSummaryVO summary = new VoteSummaryVO();
        summary.setTitle(vote.getTitle());
        summary.setExplain(vote.getExplain());

        List<VoteOptionPO> options = optionMapper.selectByParentId(voteId);
        List<VoteCountVO> countList = new ArrayList<>();

        int totalUserNum = 0;
        String lastSubmitTime = null;

        for (VoteOptionPO option : options) {
            VoteCountVO countVO = new VoteCountVO();
            int userNum = answerMapper.countDistinctUser(option.getId());
            countVO.setTotalVoteNum(userNum);
            countList.add(countVO);
            totalUserNum += userNum;

            // 获取最后的提交时间
            List<VoteUserAnswerPO> answers = answerMapper.selectByParentId(option.getId());
            if (!answers.isEmpty()) {
                lastSubmitTime = answers.get(answers.size() - 1).getCreateTime()
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            }
        }

        summary.setVoteNums(countList);
        summary.setSubmitUserNum(totalUserNum);
        summary.setLastSubmitTime(lastSubmitTime);

        List<Map<String, Object>> authUsers = voteMapper.getAuthUserList(voteId);
        summary.setMaxUserNum(authUsers.size());

        return summary;
    }

    @Override
    public VoteSummaryVO getUserVoteSummary(Long voteId, Long userId) {
        VoteSummaryVO summary = getVoteSummary(voteId);

        // 获取用户投票答案
        List<Map<String, Object>> answers = voteMapper.getVoteAnswerList(voteId, userId);
        if (!answers.isEmpty()) {
            summary.setLastSubmitTime(String.valueOf(answers.get(0).get("answer")));
        }

        return summary;
    }

    @Override
    public boolean isVoteInTime(Long voteId) {
        VotePO vote = voteMapper.selectById(voteId);
        if (vote == null) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now();

        // 更新已开始的投票状态
        if (vote.getState() == 2 && vote.getStartTime() != null && !now.isBefore(vote.getStartTime())) {
            voteMapper.updateVoteState(voteId, 3); // 已开始
            vote.setState(3);
        }

        // 检查状态是否为已开始
        if (vote.getState() != 3) {
            return false;
        }

        // 检查结束时间
        if (vote.getEndTime() != null && now.isAfter(vote.getEndTime())) {
            voteMapper.updateVoteState(voteId, 4); // 已结束
            return false;
        }

        return true;
    }

    @Override
    public boolean checkUserVoteAuth(Long voteId, Long userId) {
        int count = voteMapper.isUserAuthVote(voteId, userId);
        return count > 0;
    }

    @Override
    public boolean hasUserVoted(Long voteId, Long userId) {
        int count = voteMapper.findUserVoteState(userId, voteId);
        return count > 0;
    }

    @Override
    public HomeTotalVO getHomeTotal(Long userId) {
        HomeTotalVO total = new HomeTotalVO();

        // 统计我发起的
        long myCreateCount = voteMapper.selectCount(
                new LambdaQueryWrapper<VotePO>()
                        .eq(VotePO::getCreateUser, String.valueOf(userId)));

        // 统计我要参与的（未投票）
        long notSubmitCount = voteMapper.selectCount(
                new LambdaQueryWrapper<VotePO>()
                        .eq(VotePO::getState, 3)); // 已开始

        // 统计我已经参与的
        long submitCount = voteMapper.selectCount(
                new LambdaQueryWrapper<VotePO>()
                        .eq(VotePO::getState, 4)); // 已结束

        total.setMyCreate((int) myCreateCount);
        total.setNotSubmit((int) notSubmitCount);
        total.setSubmitComplete((int) submitCount);

        return total;
    }

    @Override
    public Map<String, Object> getMyCreateVotePage(VoteQueryDTO query, Long userId) {
        Page<VotePO> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<VotePO> pageResult = voteMapper.selectMyCreateVote(page, String.valueOf(userId));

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
        Page<VotePO> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<VotePO> pageResult = voteMapper.selectMyParticipateVote(page, userId, submitState);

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
        voteMapper.updateAllStartVote();
        voteMapper.updateAllEndVote();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchDeleteVote(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return false;
        }
        for (Long id : ids) {
            deleteVote(id);
        }
        return true;
    }

    private VoteVO convertToVO(VotePO po) {
        VoteVO vo = new VoteVO();
        vo.setId(po.getId());
        vo.setTitle(po.getTitle());
        vo.setExplain(po.getExplain());
        vo.setState(po.getState());
        vo.setStartTime(po.getStartTime());
        vo.setEndTime(po.getEndTime());
        vo.setAuthAllUser(po.getAuthAllUser());
        vo.setEverydayMaxNum(po.getEverydayMaxNum());
        vo.setCreateUser(po.getCreateUser());
        vo.setShowContent(po.getShowContent());
        vo.setActivityId(po.getActivityId());
        vo.setBackgroundPhoto(po.getBackgroundPhoto());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateTime(po.getUpdateTime());

        // 设置状态名称
        if (po.getState() != null) {
            switch (po.getState()) {
                case 1 -> vo.setStateName("未发布");
                case 2 -> vo.setStateName("已发布");
                case 3 -> vo.setStateName("已开始");
                case 4 -> vo.setStateName("已结束");
                default -> vo.setStateName("未知");
            }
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
