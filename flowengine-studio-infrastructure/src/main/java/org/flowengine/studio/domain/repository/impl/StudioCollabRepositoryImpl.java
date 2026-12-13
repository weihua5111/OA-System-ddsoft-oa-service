package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioCollabOpMapper;
import org.flowengine.infrastructure.studio.mapper.StudioCollabSnapshotMapper;
import org.flowengine.infrastructure.studio.mapper.StudioMemberMapper;
import org.flowengine.infrastructure.studio.mapper.StudioShareMapper;
import org.flowengine.infrastructure.studio.persistence.StudioCollabOpPO;
import org.flowengine.infrastructure.studio.persistence.StudioCollabSnapshotPO;
import org.flowengine.infrastructure.studio.persistence.StudioMemberPO;
import org.flowengine.infrastructure.studio.persistence.StudioSharePO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioCollabOpConverter;
import org.flowengine.infrastructure.studio.persistence.converter.StudioCollabSnapshotConverter;
import org.flowengine.infrastructure.studio.persistence.converter.StudioMemberConverter;
import org.flowengine.infrastructure.studio.persistence.converter.StudioShareConverter;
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
 * M4 studio B2：Mapper 挂钩 PO，域实体经转换器出入；自增 ID 在 insert 后回写域实体。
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
        return StudioMemberConverter.toDomain(memberMapper.selectOne(new LambdaQueryWrapper<StudioMemberPO>()
                .eq(StudioMemberPO::getProjectId, projectId)
                .eq(StudioMemberPO::getUserId, userId)
                .last("limit 1")));
    }

    @Override
    public long countMembers(String projectId) {
        return memberMapper.selectCount(new LambdaQueryWrapper<StudioMemberPO>()
                .eq(StudioMemberPO::getProjectId, projectId));
    }

    @Override
    public int insertMember(StudioMember member) {
        StudioMemberPO po = StudioMemberConverter.toPO(member);
        int rows = memberMapper.insert(po);
        // 自增 ID 由 MP 生成，回写域实体保持调用方语义
        member.setId(po.getId());
        return rows;
    }

    @Override
    public int updateMember(StudioMember member) {
        return memberMapper.updateById(StudioMemberConverter.toPO(member));
    }

    @Override
    public List<StudioMember> listMembers(String projectId) {
        return StudioMemberConverter.toDomainList(memberMapper.selectList(new LambdaQueryWrapper<StudioMemberPO>()
                .eq(StudioMemberPO::getProjectId, projectId)));
    }

    @Override
    public StudioShare findShareByTokenHash(String projectId, String tokenHash) {
        return StudioShareConverter.toDomain(shareMapper.selectOne(new LambdaQueryWrapper<StudioSharePO>()
                .eq(StudioSharePO::getProjectId, projectId)
                .eq(StudioSharePO::getTokenHash, tokenHash)
                .last("limit 1")));
    }

    @Override
    public StudioShare findShareByProject(String projectId) {
        return StudioShareConverter.toDomain(shareMapper.selectOne(new LambdaQueryWrapper<StudioSharePO>()
                .eq(StudioSharePO::getProjectId, projectId)
                .last("limit 1")));
    }

    @Override
    public int insertShare(StudioShare share) {
        StudioSharePO po = StudioShareConverter.toPO(share);
        int rows = shareMapper.insert(po);
        // 自增 ID 由 MP 生成，回写域实体保持调用方语义
        share.setId(po.getId());
        return rows;
    }

    @Override
    public int updateShare(StudioShare share) {
        return shareMapper.updateById(StudioShareConverter.toPO(share));
    }

    @Override
    public int deleteOpsByProject(String projectId) {
        return opMapper.delete(new LambdaQueryWrapper<StudioCollabOpPO>()
                .eq(StudioCollabOpPO::getProjectId, projectId));
    }

    @Override
    public List<StudioCollabOp> selectRecentOps(String projectId, int limit) {
        return StudioCollabOpConverter.toDomainList(opMapper.selectList(new LambdaQueryWrapper<StudioCollabOpPO>()
                .eq(StudioCollabOpPO::getProjectId, projectId)
                .orderByDesc(StudioCollabOpPO::getSeq)
                .last("limit " + limit)));
    }

    @Override
    public List<StudioCollabOp> selectOpsAfter(String projectId, long sinceSeq) {
        return StudioCollabOpConverter.toDomainList(opMapper.selectList(new LambdaQueryWrapper<StudioCollabOpPO>()
                .eq(StudioCollabOpPO::getProjectId, projectId)
                .gt(StudioCollabOpPO::getSeq, sinceSeq)
                .orderByAsc(StudioCollabOpPO::getSeq)));
    }

    @Override
    public List<StudioCollabOp> selectOpsRange(String projectId, long sinceSeq, long throughSeq) {
        return StudioCollabOpConverter.toDomainList(opMapper.selectList(new LambdaQueryWrapper<StudioCollabOpPO>()
                .eq(StudioCollabOpPO::getProjectId, projectId)
                .gt(StudioCollabOpPO::getSeq, sinceSeq)
                .le(StudioCollabOpPO::getSeq, throughSeq)
                .orderByAsc(StudioCollabOpPO::getSeq)));
    }

    @Override
    public int insertOp(StudioCollabOp op) {
        StudioCollabOpPO po = StudioCollabOpConverter.toPO(op);
        int rows = opMapper.insert(po);
        // 自增 ID 由 MP 生成，回写域实体保持调用方语义
        op.setId(po.getId());
        return rows;
    }

    @Override
    public StudioCollabSnapshot findSnapshot(String projectId) {
        return StudioCollabSnapshotConverter.toDomain(snapshotMapper.selectById(projectId));
    }

    @Override
    public int deleteSnapshotsByProject(String projectId) {
        return snapshotMapper.delete(new LambdaQueryWrapper<StudioCollabSnapshotPO>()
                .eq(StudioCollabSnapshotPO::getProjectId, projectId));
    }

    @Override
    public int upsertSnapshot(StudioCollabSnapshot snapshot) {
        if (snapshotMapper.selectById(snapshot.getProjectId()) == null) {
            return snapshotMapper.insert(StudioCollabSnapshotConverter.toPO(snapshot));
        }
        return snapshotMapper.updateById(StudioCollabSnapshotConverter.toPO(snapshot));
    }

    @Override
    public int logicalDeleteMembersByProject(String projectId) {
        return memberMapper.update(null, new LambdaUpdateWrapper<StudioMemberPO>()
                .eq(StudioMemberPO::getProjectId, projectId)
                .eq(StudioMemberPO::getDelFlag, MEMBER_NOT_DELETED)
                .set(StudioMemberPO::getDelFlag, MEMBER_DELETED));
    }

    @Override
    public int logicalDeleteSharesByProject(String projectId) {
        return shareMapper.update(null, new LambdaUpdateWrapper<StudioSharePO>()
                .eq(StudioSharePO::getProjectId, projectId)
                .eq(StudioSharePO::getDelFlag, MEMBER_NOT_DELETED)
                .set(StudioSharePO::getDelFlag, MEMBER_DELETED));
    }
}
