package org.flowengine.web.vote;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.vote.dto.*;
import org.flowengine.application.vote.service.VoteApplicationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 20260417-投票管理接口
 * 迁移自 jeespring-community/vote/VoteController.java
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/vote")
@Tag(name = "投票管理", description = "电子投票创建、参与、结果统计")
public class VoteController {

    private final VoteApplicationService voteService;

    /**
     * 20260417-保存投票
     */
    @SaCheckPermission("vote:manage")
    @PostMapping("/saveVote")
    @Operation(summary = "保存投票", description = "新增或更新投票")
    public R<Long> saveVote(@Validated @RequestBody VoteSaveDTO dto) {
        try {
            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();
            Long result = voteService.saveVote(dto, userId, userName);
            return R.ok(result);
        } catch (VoteApplicationService.VoteException e) {
            log.warn("保存投票失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("保存投票失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260417-获取投票详情（编辑用）
     */
    @GetMapping("/editVoteData")
    @Operation(summary = "获取投票详情", description = "编辑时获取投票详细信息")
    public R<VoteVO> editVoteData(@Parameter(description = "投票ID") @RequestParam Long id) {
        try {
            Long userId = LoginHelper.getUserId();
            VoteVO result = voteService.getVoteForEdit(id, userId);
            if (result != null) {
                return R.ok(result);
            } else {
                return R.fail("投票不存在");
            }
        } catch (VoteApplicationService.VoteException e) {
            log.warn("获取投票详情失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("获取投票详情失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-获取投票预览
     */
    @GetMapping("/previewVoteData")
    @Operation(summary = "获取投票预览", description = "查看投票详细信息")
    public R<VoteVO> previewVoteData(@Parameter(description = "投票ID") @RequestParam Long id) {
        try {
            Long userId = LoginHelper.getUserId();
            VoteVO result = voteService.getVoteForPreview(id, userId);
            if (result != null) {
                return R.ok(result);
            } else {
                return R.fail("投票不存在");
            }
        } catch (Exception e) {
            log.error("获取投票预览失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-更新投票状态
     */
    @SaCheckPermission("vote:manage")
    @GetMapping("/updateVoteState")
    @Operation(summary = "更新投票状态", description = "发布、开始、结束投票")
    public R<Void> updateVoteState(
            @Parameter(description = "投票ID") @RequestParam Long id,
            @Parameter(description = "状态：1-未发布 2-已发布 3-已开始 4-已结束") @RequestParam Integer state) {
        try {
            Long userId = LoginHelper.getUserId();
            boolean result = voteService.updateVoteState(id, state, userId);
            return result ? R.ok() : R.fail("更新失败：无权限");
        } catch (Exception e) {
            log.error("更新投票状态失败", e);
            return R.fail("更新失败");
        }
    }

    /**
     * 20260417-保存用户投票结果
     */
    @GetMapping("/saveUserVoteResults")
    @Operation(summary = "保存用户投票结果", description = "用户提交投票答案")
    public R<Void> saveUserVoteResults(
            @Parameter(description = "投票ID") @RequestParam Long id,
            @Parameter(description = "选项ID，多个用逗号分隔") @RequestParam String ids,
            @Parameter(description = "投票结果，多个用逗号分隔") @RequestParam String results) {
        try {
            Long userId = LoginHelper.getUserId();
            voteService.saveUserVote(id, ids, results, userId);
            return R.ok();
        } catch (VoteApplicationService.VoteException e) {
            log.warn("保存投票结果失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("保存投票结果失败", e);
            return R.fail("保存失败");
        }
    }

    /**
     * 20260417-获取投票汇总（管理员）
     */
    @GetMapping("/getVoteSummary")
    @Operation(summary = "获取投票汇总", description = "发起人或管理员查看投票统计结果")
    public R<VoteSummaryVO> getVoteSummary(@Parameter(description = "投票ID") @RequestParam Long id) {
        try {
            Long userId = LoginHelper.getUserId();
            VoteSummaryVO result = voteService.getVoteSummary(id, userId);
            return R.ok(result);
        } catch (VoteApplicationService.VoteException e) {
            log.warn("获取投票汇总失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("获取投票汇总失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-获取用户投票汇总
     */
    @GetMapping("/getUserVoteSummary")
    @Operation(summary = "获取用户投票汇总", description = "用户查看自己的投票和统计")
    public R<VoteSummaryVO> getUserVoteSummary(@Parameter(description = "投票ID") @RequestParam Long id) {
        try {
            Long userId = LoginHelper.getUserId();
            VoteSummaryVO result = voteService.getUserVoteSummary(id, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取用户投票汇总失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-获取首页角标统计
     */
    @GetMapping("/getHomeTotalNum")
    @Operation(summary = "获取首页角标统计", description = "获取我发起/我要参与/已参与的统计")
    public R<HomeTotalVO> getHomeTotalNum() {
        try {
            Long userId = LoginHelper.getUserId();
            HomeTotalVO result = voteService.getHomeTotal(userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取首页统计失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-获取我发起的投票
     */
    @GetMapping("/getHomeMyCreate")
    @Operation(summary = "获取我发起的投票", description = "分页获取我创建的投票")
    public R<Map<String, Object>> getHomeMyCreate(
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        try {
            Long userId = LoginHelper.getUserId();
            VoteQueryDTO query = new VoteQueryDTO();
            query.setPageNo(pageNo);
            query.setPageSize(pageSize);
            Map<String, Object> result = voteService.getMyCreateVotePage(query, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取我发起的投票失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-获取我要参与的投票
     */
    @GetMapping("/getHomeMyParticipate")
    @Operation(summary = "获取我要参与的投票", description = "分页获取待参与的投票")
    public R<Map<String, Object>> getHomeMyParticipate(
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        try {
            Long userId = LoginHelper.getUserId();
            VoteQueryDTO query = new VoteQueryDTO();
            query.setPageNo(pageNo);
            query.setPageSize(pageSize);
            Map<String, Object> result = voteService.getMyParticipateVotePage(query, userId, "0");
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取我要参与的投票失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-获取我已经参与的投票
     */
    @GetMapping("/getMyAlreadyParticipate")
    @Operation(summary = "获取我已经参与的投票", description = "分页获取已投票的列表")
    public R<Map<String, Object>> getMyAlreadyParticipate(
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        try {
            Long userId = LoginHelper.getUserId();
            VoteQueryDTO query = new VoteQueryDTO();
            query.setPageNo(pageNo);
            query.setPageSize(pageSize);
            Map<String, Object> result = voteService.getMyParticipateVotePage(query, userId, "1");
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取我已经参与的投票失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-查询投票列表
     */
    @PostMapping("/findVoteList")
    @Operation(summary = "查询投票列表", description = "分页查询投票")
    public R<Map<String, Object>> findVoteList(@RequestBody VoteQueryDTO query) {
        try {
            voteService.updateAllStartVote();
            Map<String, Object> result = voteService.queryVotePage(query);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询投票列表失败", e);
            return R.fail("查询失败");
        }
    }

    /**
     * 20260417-删除投票
     */
    @SaCheckPermission("vote:manage")
    @GetMapping("/del")
    @Operation(summary = "删除投票", description = "删除投票及其相关数据")
    public R<Void> deleteVote(@Parameter(description = "投票ID") @RequestParam Long id) {
        try {
            Long userId = LoginHelper.getUserId();
            boolean result = voteService.deleteVote(id, userId);
            return result ? R.ok() : R.fail("删除失败：仅发起人或管理员可删除");
        } catch (Exception e) {
            log.error("删除投票失败", e);
            return R.fail("删除失败");
        }
    }
}
