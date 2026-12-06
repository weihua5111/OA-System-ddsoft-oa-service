package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioCollabOpMapper;
import org.flowengine.infrastructure.studio.mapper.StudioCollabSnapshotMapper;
import org.flowengine.infrastructure.studio.mapper.StudioMemberMapper;
import org.flowengine.infrastructure.studio.mapper.StudioShareMapper;
import org.flowengine.studio.domain.model.entity.StudioCollabOp;
import org.flowengine.studio.domain.model.entity.StudioCollabSnapshot;
import org.flowengine.studio.domain.model.entity.StudioMember;
import org.flowengine.studio.domain.model.entity.StudioShare;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 协作域持久化实现（DDD Infrastructure 层）。
 * 2026-12-06 F1 清欠：查询条件自 StudioCollabApplicationService 逐字迁移，语义零改动。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioCollabRepositoryImpl implements StudioCollabRepository {

    /** 成员/分享逻辑删除标记：已删除 */
    private static final Integer MEMBER_DELETED = 1;
    /** 成员/分享逻辑删除标记：正常 */
    private static final Integer MEMBER_NOT_DELETED = 0;

    private final StudioCollabOpMapper opMapper;
    private final StudioCollabSnapshotMapper snapshotMapper;
    private final StudioMemberMapper memberMapper;
    private final StudioShareMapper shareMapper;

    @Override
    public StudioMember findMember(String projectId, String userId) {
        return memberMapper.selectOne(new LambdaQueryWrapper<StudioMember>()
                .eq(StudioMember::getProjectId, projectId)
                .eq(StudioMember::getUserId, userId)
                .last("limit 1"));
    }

    @Override
    public long countMembers(String projectId) {
        return memberMapper.selectCount(new LambdaQueryWrapper<StudioMember>()
                .eq(StudioMember::getProjectId, projectId));
    }

    @Override
    public int insertMember(StudioMember member) {
        return memberMapper.insert(member);
    }

    @Override
    public int updateMember(StudioMember member) {
        return memberMapper.updateById(member);
    }

    @Override
    public List<StudioMember> listMembers(String projectId) {
        return memberMapper.selectList(new LambdaQueryWrapper<StudioMember>()
                .eq(StudioMember::getProjectId, projectId));
    }

    @Override
    public StudioShare findShareByTokenHash(String projectId, String tokenHash) {
        return shareMapper.selectOne(new LambdaQueryWrapper<StudioShare>()
                .eq(StudioShare::getProjectId, projectId)
                .eq(StudioShare::getTokenHash, tokenHash)
                .last("limit 1"));
    }

    @Override
    public StudioShare findShareByProject(String projectId) {
        return shareMapper.selectOne(new LambdaQueryWrapper<StudioShare>()
                .eq(StudioShare::getProjectId, projectId)
                .last("limit 1"));
    }

    @Override
    public int insertShare(StudioShare share) {
        return shareMapper.insert(share);
    }

    @Override
    public int updateShare(StudioShare share) {
        return shareMapper.updateById(share);
    }

    @Override
    public int deleteOpsByProject(String projectId) {
        return opMapper.delete(new LambdaQueryWrapper<StudioCollabOp>()
                .eq(StudioCollabOp::getProjectId, projectId));
    }

    @Override
    public List<StudioCollabOp> selectRecentOps(String projectId, int limit) {
        return opMapper.selectList(new LambdaQueryWrapper<StudioCollabOp>()
                .eq(StudioCollabOp::getProjectId, projectId)
                .orderByDesc(StudioCollabOp::getSeq)
                .last("limit " + limit));
    }

    @Override
    public List<StudioCollabOp> selectOpsAfter(String projectId, long sinceSeq) {
        return opMapper.selectList(new LambdaQueryWrapper<StudioCollabOp>()
                .eq(StudioCollabOp::getProjectId, projectId)
                .gt(StudioCollabOp::getSeq, sinceSeq)
                .orderByAsc(StudioCollabOp::getSeq));
    }

    @Override
    public List<StudioCollabOp> selectOpsRange(String projectId, long sinceSeq, long throughSeq) {
        return opMapper.selectList(new LambdaQueryWrapper<StudioCollabOp>()
                .eq(StudioCollabOp::getProjectId, projectId)
                .gt(StudioCollabOp::getSeq, sinceSeq)
                .le(StudioCollabOp::getSeq, throughSeq)
                .orderByAsc(StudioCollabOp::getSeq));
    }

    @Override
    public int insertOp(StudioCollabOp op) {
        return opMapper.insert(op);
    }

    @Override
    public StudioCollabSnapshot findSnapshot(String projectId) {
        return snapshotMapper.selectById(projectId);
    }

    @Override
    public int deleteSnapshotsByProject(String projectId) {
        return snapshotMapper.delete(new LambdaQueryWrapper<StudioCollabSnapshot>()
                .eq(StudioCollabSnapshot::getProjectId, projectId));
    }

    @Override
    public int upsertSnapshot(StudioCollabSnapshot snapshot) {
        if (snapshotMapper.selectById(snapshot.getProjectId()) == null) {
            return snapshotMapper.insert(snapshot);
        }
        return snapshotMapper.updateById(snapshot);
    }

    @Override
    public int logicalDeleteMembersByProject(String projectId) {
        return memberMapper.update(null, new LambdaUpdateWrapper<StudioMember>()
                .eq(StudioMember::getProjectId, projectId)
                .eq(StudioMember::getDelFlag, MEMBER_NOT_DELETED)
                .set(StudioMember::getDelFlag, MEMBER_DELETED));
    }

    @Override
    public int logicalDeleteSharesByProject(String projectId) {
        return shareMapper.update(null, new LambdaUpdateWrapper<StudioShare>()
                .eq(StudioShare::getProjectId, projectId)
                .eq(StudioShare::getDelFlag, MEMBER_NOT_DELETED)
                .set(StudioShare::getDelFlag, MEMBER_DELETED));
    }
}
