package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.OfficeGroupVO;
import org.flowengine.workflow.application.workflow.dto.StepUserVO;
import org.flowengine.workflow.domain.model.user.SysDept;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 下一步用户服务
 * 用于获取下一步骤的用户信息，并按部门分组返回
 *
 * 20261014-A0-2 第 6 批：SysUserMapper/SysDeptMapper 直连收敛为
 * {@link SysUserRepository} / {@link SysDeptRepository} 两个既有领域端口（均为复用，未新建）。
 *
 * @author system
 */
@Service
@RequiredArgsConstructor
public class NextStepUserService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(NextStepUserService.class);

    private final SysUserRepository sysUserRepository;
    private final SysDeptRepository sysDeptRepository;

    /**
     * 根据用户ID列表获取按部门分组的用户信息
     *
     * @param userIds 用户ID列表
     * @return 按部门分组的用户列表
     */
    public List<OfficeGroupVO> getOfficeGroupUsers(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }

        // 查询用户详情（包含部门信息）
        List<SysUser> users = sysUserRepository.findByUserIds(userIds);
        if (users == null || users.isEmpty()) {
            return Collections.emptyList();
        }

        // 按部门ID分组
        Map<Long, List<SysUser>> usersByDept = users.stream()
                .filter(u -> u.getDeptId() != null)
                .collect(Collectors.groupingBy(SysUser::getDeptId));

        // 收集所有部门ID
        List<Long> deptIds = new ArrayList<>(usersByDept.keySet());

        // 查询部门信息
        Map<Long, SysDept> deptMap = new HashMap<>();
        if (!deptIds.isEmpty()) {
            List<SysDept> depts = sysDeptRepository.findByDeptIds(deptIds);
            if (depts != null) {
                deptMap = depts.stream()
                        .collect(Collectors.toMap(SysDept::getDeptId, d -> d, (a, b) -> a));
            }
        }

        // 构建按部门分组的用户列表
        List<OfficeGroupVO> result = new ArrayList<>();
        for (Map.Entry<Long, List<SysUser>> entry : usersByDept.entrySet()) {
            Long deptId = entry.getKey();
            List<SysUser> deptUsers = entry.getValue();

            OfficeGroupVO officeGroup = OfficeGroupVO.builder()
                    .id(String.valueOf(deptId))
                    .type("dept")
                    .build();

            // 设置部门名称
            SysDept dept = deptMap.get(deptId);
            officeGroup.setName(dept != null ? dept.getDeptName() : "未知部门");

            // 转换用户信息
            List<StepUserVO> userInfos = deptUsers.stream()
                    .map(this::convertToStepUserVO)
                    .collect(Collectors.toList());
            officeGroup.setChildUser(userInfos);

            result.add(officeGroup);
        }

        // 按部门名称排序
        result.sort(Comparator.comparing(OfficeGroupVO::getName));
        return result;
    }

    /**
     * 获取主办人按部门分组
     *
     * @param sponsorUserIds 主办人用户ID列表
     * @return 按部门分组的主办人列表
     */
    public List<OfficeGroupVO> getSponsorsOffice(List<String> sponsorUserIds) {
        return getOfficeGroupUsers(sponsorUserIds);
    }

    /**
     * 获取经办人按部门分组
     *
     * @param participantUserIds 经办人用户ID列表
     * @return 按部门分组的经办人列表
     */
    public List<OfficeGroupVO> getParticipantsOffice(List<String> participantUserIds) {
        return getOfficeGroupUsers(participantUserIds);
    }

    /**
     * 获取抄送人按部门分组
     *
     * @param copyUserIds 抄送人用户ID列表
     * @return 按部门分组的抄送人列表
     */
    public List<OfficeGroupVO> getCopyUserOffice(List<String> copyUserIds) {
        return getOfficeGroupUsers(copyUserIds);
    }

    /**
     * 将用户领域模型转换为StepUserVO
     */
    private StepUserVO convertToStepUserVO(SysUser user) {
        return StepUserVO.builder()
                .id(String.valueOf(user.getUserId()))
                .userName(user.getUserName())
                .name(user.getNickName() != null ? user.getNickName() : user.getUserName())
                .nickName(user.getNickName())
                .photo(user.getAvatar() != null ? String.valueOf(user.getAvatar()) : null)
                .deptId(user.getDeptId() != null ? String.valueOf(user.getDeptId()) : null)
                .build();
    }
}