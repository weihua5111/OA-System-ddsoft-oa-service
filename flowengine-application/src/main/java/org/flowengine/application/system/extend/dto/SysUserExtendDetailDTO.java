package org.flowengine.application.system.extend.dto;

import java.time.LocalDateTime;

/**
 * 用户扩展详情DTO
 *
 * @author ChenWeihua
 */
public record SysUserExtendDetailDTO(
        Long extendId,
        Long userId,

        // 工号与组织
        String no,
        String phone,
        String officeNum,
        String viceOffice,
        String viceOfficeName,
        String officeIds,

        // HR信息
        LocalDateTime entryDate,
        String entryYear,
        LocalDateTime birthday,
        String nativePlace,
        String post,
        String postName,
        String positionLevel,
        String postLevel,
        String onTheJob,
        String userRole,

        // 认证信息
        String authNumber,
        String authName,
        String loginProtect,

        // 地址
        String address,
        String currentAddress,
        String homeAddress,

        // 身份
        String cardId,

        // 教育
        String degree,
        String profession,
        String maritalStatus,
        String political,
        String commonLanguage,

        // 党员
        Boolean isPartyMember,
        LocalDateTime joinDate,
        String joinAddress,
        String joinType,
        LocalDateTime workerDate,
        String workerInfo,
        String updateLog,

        // 证件
        String frontcardImage,
        String backcardImage,
        String electronicPhoto,

        // 其他
        String qrCode,
        String wxqrcode,
        String oauthId,
        String oauthSecret,
        String autographPhoto,
        Integer sortNum,
        Boolean demoFlag,
        String loginUser,
        LocalDateTime loginUserTime,
        Integer grade,
        Integer fileNum,
        String imDeptName,

        // 审计
        String createBy,
        LocalDateTime createTime,
        String updateBy,
        LocalDateTime updateTime
) {
}
