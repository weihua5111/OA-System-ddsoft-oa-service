package org.flowengine.okr.application.support;

import org.flowengine.okr.domain.entity.FeOkrObjectiveReply;
import org.flowengine.okr.domain.repository.FeOkrObjectiveCollaboratorRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveReplyRepository;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 目标协作人、目标回复两个端口的最小替身。
 *
 * <p>20261107-chenweihua：这两张关联表只在目标链路的<b>协作人/回复</b>用例里有意义，
 * 其余用例（写路径、数据权限接线、统计、打卡等）构造 {@code ObjectiveApplicationService}
 * 时只需占位，传空实现即可。
 *
 * <p>刻意不在这里放可写数据的实现：共享桩一旦能返回内容，
 * 别的用例就可能拿到本该为空的协作人名单而使断言假绿——
 * 真要用协作人数据的用例，自己建桩。
 */
public final class OkrTestRelationRepos {

    private OkrTestRelationRepos() {
    }

    /** 无协作人的空实现：任何目标都查不到协作人，也未参与任何协作。 */
    public static FeOkrObjectiveCollaboratorRepository emptyCollaborators() {
        return new FeOkrObjectiveCollaboratorRepository() {
            @Override
            public List<Long> selectUserIdsByObjectiveId(Long objectiveId) {
                return List.of();
            }

            @Override
            public Map<Long, List<Long>> selectUserIdsByObjectiveIds(Collection<Long> objectiveIds) {
                return Map.of();
            }

            @Override
            public List<Long> selectObjectiveIdsByUserId(Long userId) {
                return List.of();
            }

            @Override
            public boolean exists(Long objectiveId, Long userId) {
                return false;
            }

            @Override
            public void replace(Long objectiveId, List<Long> userIds) {
                // 无持久化，覆盖写入自然无效果
            }
        };
    }

    /** 无回复的空实现：查不到回复，写入不落库。 */
    public static FeOkrObjectiveReplyRepository emptyReplies() {
        return new FeOkrObjectiveReplyRepository() {
            @Override
            public FeOkrObjectiveReply selectById(Long id) {
                return null;
            }

            @Override
            public List<FeOkrObjectiveReply> selectByObjectiveId(Long objectiveId) {
                return List.of();
            }

            @Override
            public Long insert(FeOkrObjectiveReply reply) {
                return reply == null ? null : reply.getId();
            }

            @Override
            public int deleteById(Long id) {
                return 0;
            }

            @Override
            public int deleteByObjectiveId(Long objectiveId) {
                return 0;
            }
        };
    }
}
